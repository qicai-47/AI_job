package com.example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.server.servlet.context.ServletComponentScan;

@ServletComponentScan
@SpringBootApplication
public class  WebAiApplication {

    public static void main(String[] args) {
        SpringApplication.run(WebAiApplication.class, args);
    }

}
