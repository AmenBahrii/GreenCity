package tn.esprit.greencity.operations;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class FieldOperationsApplication {
    public static void main(String[] args) {
        SpringApplication.run(FieldOperationsApplication.class, args);
    }
}
