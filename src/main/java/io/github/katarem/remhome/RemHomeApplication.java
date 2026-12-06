package io.github.katarem.remhome;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class RemHomeApplication {

    public static void main(String[] args) {
        SpringApplication.run(RemHomeApplication.class, args);
    }
}
