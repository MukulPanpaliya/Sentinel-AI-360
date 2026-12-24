package dev.sentinel.inventory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
@SpringBootApplication(scanBasePackages={"dev.sentinel.inventory","dev.sentinel.common"})
@EnableScheduling
public class InventoryApplication {
 public static void main(String[] args){SpringApplication.run(InventoryApplication.class,args);}
}
