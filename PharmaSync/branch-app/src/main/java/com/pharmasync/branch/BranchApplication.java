package com.pharmasync.branch;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BranchApplication {
    public static void main(String[] args) {
        SpringApplication.run(BranchApplication.class, args);
    }
}
