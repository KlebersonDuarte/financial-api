package com.example.financial_api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// @SpringBootApplication turns on auto-configuration and scans this package and all
// sub-packages for controllers, services and repositories. Keep this class in the
// root package so everything below it is found.
@SpringBootApplication
public class FinancialApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(FinancialApiApplication.class, args);
    }
}
