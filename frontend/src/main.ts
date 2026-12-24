import { Component, OnDestroy, inject } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';
import { HttpClient, HttpHeaders, provideHttpClient } from '@angular/common/http';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
interface Service { service:string; status:string; mode:string; checkedAt:string; latencyMs?:number; reason?:string }
interface Incident { id:string; service:string; status:string; title:string; event_count:number; opened_at:string; last_seen_at:string; resolved_at?:string }
interface Evidence { event_id:string; event_type:string; message:string; correlation_id:string; occurred_at:string }
interface Audit { actor:string; result:string; detail:string; created_at:string }
interface Order { id:string; sku:string; quantity:number; status:string; detail:string; created_at:string }
interface Overview { services:Service[]; incidents:Incident[]; counts:{active:number;resolved:number;events:number} }
interface Details {incident:Incident; events:Evidence[]; audit:Audit[]}
interface Analysis {mode:string; analysis:string; baseline:string; warning?:string}
@Component({
 selector:'app-root',standalone:true,imports:[CommonModule,FormsModule],
 templateUrl:'./app.html'
})
class App implements OnDestroy {
 private http=inject(HttpClient);
 user='operator'; password=''; auth=''; authenticated=false; page='overview';
 overview:Overview={services:[],incidents:[],counts:{active:0,resolved:0,events:0}};
 selected?:Details; analysis?:Analysis; orders:Order[]=[]; breakers:Record<string,string>={};
 faultService='payment'; faultMode='ERROR'; sku='LAPTOP'; quantity=1;
 connection='Connecting'; lastUpdate=''; busy=''; error=''; note=''; private timer?:ReturnType<typeof setInterval>;
 private requestVersion=0;
 get healthy(){return this.overview.services.filter(s=>s.status==='UP').length}
 get operator(){return this.user==='operator'}
 get incidentList(){return this.overview.incidents}
 private headers(){return new HttpHeaders({'Authorization':this.auth,'X-Lab-Request':'sentinel-ui'})}
 private get<T>(path:string){return firstValueFrom(this.http.get<T>('/api/sentinel'+path,{headers:this.headers()}))}
 private post<T>(path:string,body:unknown){return firstValueFrom(this.http.post<T>('/api/sentinel'+path,body,{headers:this.headers()}))}
 private describe(e:any){return e?.status===401?'Invalid credentials or session.':e?.status===403?'Operator permission required.':e?.error?.detail||e?.error?.message||'Request failed. Check service connectivity and logs.'}
 async login(){
  this.error='';this.busy='login';
  try{
   this.auth='Basic '+btoa(this.user+':'+this.password);
   this.overview=await this.get<Overview>('/overview');this.authenticated=true;this.password='';
   this.connection='Live';this.lastUpdate=new Date().toLocaleTimeString();
   await this.refreshOrders();
   this.timer=setInterval(()=>{void this.refresh()},5000);
  }catch(e){this.error=this.describe(e);this.auth='';}finally{this.busy=''}
 }
 logout(){if(this.timer)clearInterval(this.timer);this.requestVersion++;this.auth='';this.authenticated=false;this.selected=undefined;this.analysis=undefined;this.error='';this.note='';this.page='overview';this.orders=[];this.breakers={};this.overview={services:[],incidents:[],counts:{active:0,resolved:0,events:0}}}
 ngOnDestroy(){if(this.timer)clearInterval(this.timer)}
 async refresh(){
  if(!this.authenticated)return;
  try{
   const data=await this.get<Overview>('/overview');if(!this.authenticated)return;
   this.overview=data;this.connection='Live';this.lastUpdate=new Date().toLocaleTimeString();
   if(this.selected){const id=this.selected.incident.id;const d=await this.get<Details>('/incidents/'+id);if(this.selected?.incident.id===id)this.selected=d;}
   await this.refreshOrders();
  }catch{this.connection='Disconnected'}
 }
 async refreshOrders(){try{const [o,b]=await Promise.all([firstValueFrom(this.http.get<Order[]>('/api/orders')),firstValueFrom(this.http.get<Record<string,string>>('/api/orders/breakers'))]);if(this.authenticated){this.orders=o;this.breakers=b}}catch{/* retain last observation, dashboard marks refresh errors for Sentinel separately */}}
 navigate(page:string){this.page=page;this.error='';this.note=''}
 async select(incident:Incident){
  this.page='incidents';this.error='';this.analysis=undefined;this.selected=undefined;
  const version=++this.requestVersion;
  try{const d=await this.get<Details>('/incidents/'+incident.id);if(version===this.requestVersion)this.selected=d}catch(e){this.error=this.describe(e)}
 }
 async injectFault(){
  this.error='';this.note='';this.busy='fault';
  try{await this.post('/faults',{service:this.faultService,mode:this.faultMode});this.note='Fault enabled. Health polling and Kafka delivery will update incidents shortly.';await this.refresh()}catch(e){this.error=this.describe(e)}finally{this.busy=''}
 }
 async createOrder(){
  this.error='';this.note='';this.busy='order';
  try{
   const id=crypto.randomUUID();const o=await firstValueFrom(this.http.post<Order>('/api/orders',{id,sku:this.sku,quantity:this.quantity}));
   this.note='Order '+o.id.slice(0,8)+': '+o.status+' — '+o.detail;await this.refresh();
  }catch(e){this.error=this.describe(e)}finally{this.busy=''}
 }
 async investigate(){
  if(!this.selected)return;const id=this.selected.incident.id;
  this.busy='analysis';this.error='';this.analysis=undefined;
  try{const a=await this.post<Analysis>('/incidents/'+id+'/investigate',{});if(this.selected?.incident.id===id)this.analysis=a}catch(e){this.error=this.describe(e)}finally{this.busy=''}
 }
 async recover(){
  if(!this.selected||!confirm('Approve reset of this lab service and verify its health? Existing orders will not be replayed.'))return;
  const id=this.selected.incident.id;this.busy='recover';this.note='';this.error='';
  try{const r=await this.post<{verified:boolean;detail:string}>('/incidents/'+id+'/recover',{});this.note=r.detail;await this.refresh()}catch(e){this.error=this.describe(e)}finally{this.busy=''}
 }
 label(s:string){return s==='kafka'?'Kafka':s.charAt(0).toUpperCase()+s.slice(1)+' service'}
 statusClass(s:string){return ['UP','RESOLVED','COMPLETED','CLOSED','VERIFIED'].includes(s)?'good':['DOWN','FAILED','OPEN','REJECTED','NOT_VERIFIED'].includes(s)?'bad':'warn'}
 time(s:string){if(!s||s==='Never')return '—';return new Date(s).toLocaleString()}
}
bootstrapApplication(App,{providers:[provideHttpClient()]}).catch(console.error);
