package tn.esprit.greencity.citizen;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class CitizenComplaintApplication {
    public static void main(String[] args) {
        SpringApplication.run(CitizenComplaintApplication.class, args);
    }
}
