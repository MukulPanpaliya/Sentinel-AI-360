# Run AFTER startup. Uses the local lab only and adds real demo orders to your PostgreSQL databases.
param([string]$Password="sentinel-demo",[string]$Base="http://localhost:8090")
$ErrorActionPreference="Stop"
$auth=[Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("operator:$Password"))
$h=@{Authorization="Basic $auth";"X-Lab-Request"="sentinel-ui"}
function Order { Invoke-RestMethod -Method Post -Uri "$Base/api/orders" -ContentType "application/json" -Body (@{id=[guid]::NewGuid().ToString();sku="HEADPHONES";quantity=1}|ConvertTo-Json) }
$baseline=Order
if ($baseline.status -ne "COMPLETED") { throw "Baseline order did not complete: $($baseline.status)" }
Invoke-RestMethod -Uri "$Base/api/sentinel/faults" -Method Post -ContentType "application/json" -Headers $h -Body '{"service":"payment","mode":"ERROR"}' | Out-Null
try {
 $failed=Order
 if ($failed.status -eq "COMPLETED") {throw "Fault failed to impact order"}
 $incident=$null
 for($i=0;$i -lt 30;$i++){
   $o=Invoke-RestMethod -Uri "$Base/api/sentinel/overview" -Headers $h
   $incident=$o.incidents|Where-Object {$_.service -eq "payment" -and $_.status -eq "OPEN"}|Select-Object -First 1
   if($incident){break}
   Start-Sleep -Seconds 2
 }
 if(-not $incident){throw "Payment incident was not detected"}
 $analysis=Invoke-RestMethod -Uri "$Base/api/sentinel/incidents/$($incident.id)/investigate" -Method Post -Headers $h -ContentType "application/json" -Body '{}'
 Write-Host "Investigation source: $($analysis.mode)"
} finally {
 $o=Invoke-RestMethod -Uri "$Base/api/sentinel/overview" -Headers $h
 $incident=$o.incidents|Where-Object {$_.service -eq "payment" -and $_.status -eq "OPEN"}|Select-Object -First 1
 if($incident){
  $recovery=Invoke-RestMethod -Uri "$Base/api/sentinel/incidents/$($incident.id)/recover" -Method Post -Headers $h -ContentType "application/json" -Body '{}'
  if(-not $recovery.verified){throw "Recovery not verified: $($recovery.detail)"}
 }else{Write-Warning "No open payment incident to recover. Inspect the dashboard or restart payment manually."}
}
Start-Sleep -Seconds 12
$after=Order
if($after.status -ne "COMPLETED"){throw "Post-recovery order did not complete"}
Write-Host "PASS: baseline order, fault, detection, investigation, approved recovery, post-recovery order."
