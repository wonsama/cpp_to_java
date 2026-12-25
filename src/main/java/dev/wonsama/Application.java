package dev.wonsama;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Oracle PL/SQL (Package Procedure/Function) → Java(MyBatis) 4계층 Service 전환 애플리케이션 진입점.
 */
@SpringBootApplication
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
