package tn.station.ski.skiers;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class SkierServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(SkierServiceApplication.class, args);
    }
}
