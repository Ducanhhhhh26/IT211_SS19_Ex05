package springboot.ex05;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class Ex05Application {

    public static void main(String[] args) {
        SpringApplication.run(Ex05Application.class, args);
    }

}
