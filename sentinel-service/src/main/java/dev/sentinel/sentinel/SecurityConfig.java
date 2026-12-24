package dev.sentinel.sentinel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
 @Bean UserDetailsService users(@Value("${lab.operator-password}") String operator,@Value("${lab.viewer-password}") String viewer){
  var encoder=new BCryptPasswordEncoder();
  return new InMemoryUserDetailsManager(User.withUsername("operator").password(encoder.encode(operator)).roles("OPERATOR","VIEWER").build(),
      User.withUsername("viewer").password(encoder.encode(viewer)).roles("VIEWER").build());
 }
 @Bean BCryptPasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
 @Bean SecurityFilterChain security(HttpSecurity http)throws Exception{
  return http.csrf(c->c.disable()).sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
   .authorizeHttpRequests(a->a.requestMatchers("/actuator/health","/actuator/prometheus","/v3/api-docs/**","/swagger-ui/**","/swagger-ui.html").permitAll()
      .requestMatchers(HttpMethod.GET,"/api/sentinel/**").hasRole("VIEWER")
      .requestMatchers(HttpMethod.POST,"/api/sentinel/**").hasRole("OPERATOR").anyRequest().denyAll())
   .httpBasic(Customizer.withDefaults()).build();
 }
}
