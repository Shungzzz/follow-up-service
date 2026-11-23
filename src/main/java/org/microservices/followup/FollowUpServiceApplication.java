package org.microservices.followup;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class FollowUpServiceApplication {

    public static void main(String[] args){
        SpringApplication.run(
                FollowUpServiceApplication.class,
                args
        );
    }
}
