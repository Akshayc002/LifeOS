package com.lifeos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point for the LifeOS modular monolith backend.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class LifeosApplication {

    public static void main(String[] args) {
        SpringApplication.run(LifeosApplication.class, args);
    }
}
