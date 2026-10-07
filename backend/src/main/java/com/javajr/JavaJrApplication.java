package com.javajr;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class JavaJrApplication {

    public static void main(String[] args) {
        SpringApplication.run(JavaJrApplication.class, args);
    }
}