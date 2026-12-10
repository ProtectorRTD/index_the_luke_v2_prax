package dev.indexpractice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Luke Shop: a small online shop with an admin area and a support desk.
 * It is slow on purpose. Each release (package rNN) adds screens and complaints;
 * your job is to make them fast without changing what they return.
 */
@SpringBootApplication
public class LukeShopApplication {
    public static void main(String[] args) {
        SpringApplication.run(LukeShopApplication.class, args);
    }
}
