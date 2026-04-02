package com.shreyas.cicd_intelligence_platform.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import java.util.Map;

@Service
@Slf4j
public class BuildFailureConsumer {

    private final ObjectMapper mapper;

    public BuildFailureConsumer(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @KafkaListener(
            topics = "build-failure-analyzed",
            groupId = "cicd-notification-group"
    )
    public void consume(String message) {
        try {
            Map<?, ?> data = mapper.readValue(message, Map.class);

            String jobName  = (String) data.get("jobName");
            String severity = (String) data.get("severity");
            String rootCause = (String) data.get("rootCause");

            log.info("=== KAFKA NOTIFICATION RECEIVED ===");
            log.info("Job:       {}", jobName);
            log.info("Severity:  {}", severity);
            log.info("RootCause: {}", rootCause);

            if ("CRITICAL".equals(severity) || "HIGH".equals(severity)) {
                log.warn("🚨 HIGH PRIORITY ALERT — {} needs immediate attention!", jobName);
            }

        } catch (Exception e) {
            log.error("Kafka consume failed: {}", e.getMessage());
        }
    }
}