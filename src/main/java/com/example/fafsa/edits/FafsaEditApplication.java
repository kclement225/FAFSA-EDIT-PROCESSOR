package com.example.fafsa.edits;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class FafsaEditApplication {

    public static void main(String[] args) {
        SpringApplication.run(FafsaEditApplication.class, args);
    }
}
