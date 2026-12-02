package com.cqgc.samp;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.cqgc.samp.mapper")
public class SampApplication {
    public static void main(String[] args) {
        SpringApplication.run(SampApplication.class, args);
    }
}
