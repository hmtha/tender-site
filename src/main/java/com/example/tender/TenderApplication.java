package com.example.tender;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 招标采购门户网站启动类。
 *
 * <p>启动后访问：<a href="http://localhost:8080">http://localhost:8080</a>
 */
@SpringBootApplication
@EnableScheduling
public class TenderApplication {

    public static void main(String[] args) {
        SpringApplication.run(TenderApplication.class, args);
    }
}
