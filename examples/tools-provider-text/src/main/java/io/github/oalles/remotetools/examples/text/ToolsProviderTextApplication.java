package io.github.oalles.remotetools.examples.text;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Example provider application exposing text tools over Dubbo.
 */
@SpringBootApplication
public class ToolsProviderTextApplication {
    static void main(String[] args) {
        SpringApplication.run(ToolsProviderTextApplication.class, args);
    }
}
