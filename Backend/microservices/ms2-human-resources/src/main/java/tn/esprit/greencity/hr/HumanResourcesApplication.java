package tn.esprit.greencity.hr;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class HumanResourcesApplication {
    public static void main(String[] args) {
        SpringApplication.run(HumanResourcesApplication.class, args);
    }
}
