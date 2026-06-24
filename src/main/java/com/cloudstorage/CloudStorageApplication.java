package com.cloudstorage;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class CloudStorageApplication {
    public static void main(String[] args) {
        SpringApplication.run(CloudStorageApplication.class, args);
        System.out.println("🚀 Cloud Storage Application Started!");
        System.out.println("📝 Visit: http://localhost:8080");
    }
}