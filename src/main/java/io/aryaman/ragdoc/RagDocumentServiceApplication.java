package io.aryaman.ragdoc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class RagDocumentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(RagDocumentServiceApplication.class, args);
    }
}
