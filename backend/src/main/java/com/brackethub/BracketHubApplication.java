package com.brackethub;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class BracketHubApplication {

    public static void main(String[] args) {
        SpringApplication.run(BracketHubApplication.class, args);
    }
}