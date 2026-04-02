package com.shreyas.cicd_intelligence_platform.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shreyas.cicd_intelligence_platform.entity.BuildAnalysis;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import java.util.Map;

@Service
@Slf4j
public class BuildFailureProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper mapper;

    public BuildFailureProducer(KafkaTemplate<String, String> kafkaTemplate,
                                ObjectMapper mapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.mapper = mapper;
    }

    public void publishAnalysisComplete(BuildAnalysis analysis) {
        try {
            String payload = mapper.writeValueAsString(Map.of(
                    "buildId",   analysis.getBuildRecord().getId(),
                    "jobName",   analysis.getBuildRecord().getJobName(),
                    "severity",  analysis.getSeverity().name(),
                    "rootCause", analysis.getRootCause(),
                    "fix",       analysis.getSuggestedFix() != null ?
                            analysis.getSuggestedFix() : "check logs"
            ));

            kafkaTemplate.send("build-failure-analyzed", payload);
            log.info("Kafka event published for job: {}",
                    analysis.getBuildRecord().getJobName());

        } catch (Exception e) {
            log.error("Kafka publish failed: {}", e.getMessage());
        }
    }
}