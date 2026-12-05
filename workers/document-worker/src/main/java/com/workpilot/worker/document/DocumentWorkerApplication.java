package com.workpilot.worker.document;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the WorkPilot Document Worker.
 */
@SpringBootApplication
public class DocumentWorkerApplication {

    public static void main(String[] args) {
        SpringApplication.run(DocumentWorkerApplication.class, args);
    }
}
