package dev.sentinel.payment;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
@SpringBootApplication(scanBasePackages={"dev.sentinel.payment","dev.sentinel.common"})
@EnableScheduling
public class PaymentApplication {
 public static void main(String[] args){SpringApplication.run(PaymentApplication.class,args);}
}
