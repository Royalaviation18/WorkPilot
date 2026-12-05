package com.workpilot.worker.ai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the WorkPilot AI Execution Worker.
 */
@SpringBootApplication
public class AiExecutionWorkerApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiExecutionWorkerApplication.class, args);
    }
}
