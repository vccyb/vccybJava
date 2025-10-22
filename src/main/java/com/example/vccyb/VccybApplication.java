package com.example.vccyb;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.retry.annotation.EnableRetry;

@Slf4j
@EnableRetry
@SpringBootApplication
public class VccybApplication {

    public static void main(String[] args) {
        SpringApplication.run(VccybApplication.class, args);
    }



}