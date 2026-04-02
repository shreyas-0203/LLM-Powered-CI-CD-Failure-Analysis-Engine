package com.shreyas.cicd_intelligence_platform.dto;

import lombok.Data;

@Data
public class JenkinsWebhookPayload {
    private String jobName;
    private Integer buildNumber;
    private String status;
    private String branch;
    private String triggeredBy;
    private Long durationMs;
    private String logUrl;
}