package io.github.oalles.remotetools.examples.math;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Example provider application exposing math tools over Dubbo.
 */
@SpringBootApplication
public class ToolsProviderMathApplication {
    public static void main(String[] args) {
        SpringApplication.run(ToolsProviderMathApplication.class, args);
    }
}
