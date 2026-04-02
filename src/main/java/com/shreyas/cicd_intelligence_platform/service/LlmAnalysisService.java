package com.shreyas.cicd_intelligence_platform.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shreyas.cicd_intelligence_platform.dto.BuildAnalysisResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import java.util.concurrent.CompletableFuture;
import java.util.Map;
import java.util.List;

@Service
@Slf4j
public class LlmAnalysisService {

    private final ChatClient chatClient;
    private final ObjectMapper objectMapper;

    private static final String SYSTEM_PROMPT = """
            You are a senior DevOps engineer and CI/CD expert with deep knowledge
            of Jenkins, Apache Ant, Maven, WebLogic, and Oracle database environments.
            
            Your ONLY job is to analyze Jenkins build failure logs and return a
            structured JSON object. Do NOT return any explanation, markdown, or
            text outside the JSON object.
            
            Return EXACTLY this JSON structure:
            {
              "failureType": "COMPILATION | TEST | DEPENDENCY | CONFIG | NETWORK | PERMISSION | UNKNOWN",
              "rootCause": "One clear sentence: what exactly failed and why",
              "affectedComponent": "The specific class, module, or service",
              "stackTraceSummary": "2-3 line summary of the key stack trace",
              "suggestedFix": "Concrete steps: what to check and how to fix it",
              "severity": "LOW | MEDIUM | HIGH | CRITICAL",
              "confidenceScore": 0-100,
              "llmParsedSuccessfully": true
            }
            
            Severity rules:
            - CRITICAL: production deploy blocked, DB connection lost, OOM error
            - HIGH: compilation failed, missing dependency, permission denied
            - MEDIUM: test failure, config issue, non-critical service unavailable
            - LOW: warning treated as error, minor test flakiness
            
            If you cannot determine something, use UNKNOWN for failureType
            and a confidence score below 50.
            """;

    public LlmAnalysisService(ChatClient.Builder builder,
                              ObjectMapper objectMapper) {
        this.chatClient = builder
                .defaultSystem(SYSTEM_PROMPT)
                .build();
        this.objectMapper = objectMapper;
    }

    @Async("taskExecutor")
    public CompletableFuture<BuildAnalysisResponse> analyze(
            String jobName, int buildNum, String cleanedLog) {

        String userMessage = String.format(
                "Jenkins Job: %s | Build: #%d\n\nConsole Log (failure section):\n%s",
                jobName, buildNum, cleanedLog);

        try {
            String rawResponse = chatClient.prompt()
                    .user(userMessage)
                    .call()
                    .content();

            log.info("LLM raw response for job {} #{}: {}", jobName, buildNum, rawResponse);

            BuildAnalysisResponse parsed = parseResponse(rawResponse);
            return CompletableFuture.completedFuture(parsed);

        } catch (Exception e) {
            log.error("LLM call failed for job {} #{}: {}", jobName, buildNum, e.getMessage());
            return CompletableFuture.completedFuture(fallbackResponse(e));
        }
    }

    private BuildAnalysisResponse parseResponse(String raw) {
        try {
            String cleaned = raw
                    .replaceAll("```json", "")
                    .replaceAll("```", "")
                    .trim();
            BuildAnalysisResponse response =
                    objectMapper.readValue(cleaned, BuildAnalysisResponse.class);

            // Force true — if we got here, parsing succeeded
            response.setLlmParsedSuccessfully(true);
            return response;

        } catch (Exception e) {
            log.warn("Failed to parse LLM JSON: {}", e.getMessage());
            return fallbackResponse(e);
        }
    }
    private BuildAnalysisResponse fallbackResponse(Exception e) {
        return BuildAnalysisResponse.builder()
                .failureType("UNKNOWN")
                .rootCause("LLM analysis failed: " + e.getMessage())
                .suggestedFix("Check logs manually")
                .severity("MEDIUM")
                .confidenceScore(0)
                .llmParsedSuccessfully(false)
                .build();
    }

    // New method — called when RAG has partial match
    @Async("taskExecutor")
    public CompletableFuture<BuildAnalysisResponse> analyzeWithContext(
            String jobName, int buildNum,
            String cleanedLog,
            List<org.springframework.ai.document.Document> ragContext) {

        StringBuilder context = new StringBuilder(
                "\n\nSIMILAR PAST FAILURES FOR REFERENCE:\n");

        for (org.springframework.ai.document.Document doc : ragContext) {
            Map<String, Object> meta = doc.getMetadata();
            context.append(String.format(
                    "- Past cause: %s | Past fix: %s\n",
                    meta.get("rootCause"),
                    meta.get("suggestedFix")));
        }

        String userMessage = String.format(
                "Jenkins Job: %s | Build: #%d\n\nConsole Log:\n%s%s",
                jobName, buildNum, cleanedLog, context);

        try {
            String rawResponse = chatClient.prompt()
                    .user(userMessage)
                    .call()
                    .content();

            log.info("LLM (with RAG context) response for {} #{}: {}",
                    jobName, buildNum, rawResponse);

            return CompletableFuture.completedFuture(parseResponse(rawResponse));

        } catch (Exception e) {
            log.error("LLM+RAG call failed for {} #{}: {}",
                    jobName, buildNum, e.getMessage());
            return CompletableFuture.completedFuture(fallbackResponse(e));
        }
    }
}