package com.shreyas.cicd_intelligence_platform.controller;

import com.shreyas.cicd_intelligence_platform.dto.JenkinsWebhookPayload;
import com.shreyas.cicd_intelligence_platform.service.BuildAnalysisOrchestrator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/webhook")
@Slf4j
public class WebhookController {

    private final BuildAnalysisOrchestrator orchestrator;

    public WebhookController(BuildAnalysisOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    @PostMapping("/jenkins")
    public ResponseEntity<String> handleJenkinsWebhook(
            @RequestBody JenkinsWebhookPayload payload) {

        log.info("Received webhook for job: {} #{}",
                payload.getJobName(), payload.getBuildNumber());

        // Return 200 immediately - analysis runs async in background
        orchestrator.processAsync(payload);

        return ResponseEntity.accepted()
                .body("Build #" + payload.getBuildNumber()
                        + " queued for analysis");
    }
}