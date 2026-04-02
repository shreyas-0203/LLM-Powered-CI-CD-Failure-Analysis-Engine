package com.shreyas.cicd_intelligence_platform.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BuildAnalysisResponse {
    private String failureType;
    private String rootCause;
    private String affectedComponent;
    private String stackTraceSummary;
    private String suggestedFix;
    private String severity;
    private Integer confidenceScore;
    @JsonProperty("llmParsedSuccessfully")
    private Boolean llmParsedSuccessfully;
}