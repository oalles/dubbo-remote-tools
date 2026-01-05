package io.github.oalles.remotetools.examples.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Example gateway that loads remote tools and exposes an agent endpoint.
 */
@SpringBootApplication
public class AgentApplication {
    static void main(String[] args) {
        SpringApplication.run(AgentApplication.class, args);
    }
}
