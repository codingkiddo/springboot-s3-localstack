package com.example.files3;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class FileS3Application {
    public static void main(String[] args) {
        SpringApplication.run(FileS3Application.class, args);
    }
}
