package com.shreyas.cicd_intelligence_platform.service;

import com.shreyas.cicd_intelligence_platform.dto.BuildAnalysisResponse;
import com.shreyas.cicd_intelligence_platform.dto.JenkinsWebhookPayload;
import com.shreyas.cicd_intelligence_platform.entity.BuildAnalysis;
import com.shreyas.cicd_intelligence_platform.entity.BuildRecord;
import com.shreyas.cicd_intelligence_platform.kafka.BuildFailureProducer;
import com.shreyas.cicd_intelligence_platform.repository.BuildAnalysisRepository;
import com.shreyas.cicd_intelligence_platform.repository.BuildRecordRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.shreyas.cicd_intelligence_platform.dto.RagSearchResult;
import java.util.Map;

@Service
@Slf4j
public class BuildAnalysisOrchestrator {

    private final JenkinsLogFetcherService logFetcher;
    private final LogCleanerService logCleaner;
    private final LlmAnalysisService llmAnalysis;
    private final BuildRecordRepository buildRecordRepo;
    private final BuildAnalysisRepository buildAnalysisRepo;
    // Add this with the other fields
    private final RagService ragService;
    private final BuildFailureProducer kafkaProducer;

    public BuildAnalysisOrchestrator(
            JenkinsLogFetcherService logFetcher,
            LogCleanerService logCleaner,
            LlmAnalysisService llmAnalysis,
            BuildRecordRepository buildRecordRepo,
            BuildAnalysisRepository buildAnalysisRepo,
            RagService ragService,
            BuildFailureProducer kafkaProducer) {
        this.logFetcher = logFetcher;
        this.logCleaner = logCleaner;
        this.llmAnalysis = llmAnalysis;
        this.buildRecordRepo = buildRecordRepo;
        this.buildAnalysisRepo = buildAnalysisRepo;
        this.ragService = ragService;
        this.kafkaProducer = kafkaProducer;
    }

    @Async("taskExecutor")
    public void processAsync(JenkinsWebhookPayload payload) {
        try {
            log.info("Processing build: {} #{}",
                    payload.getJobName(), payload.getBuildNumber());

            // Step 1 - Save BuildRecord
            BuildRecord record = saveBuildRecord(payload);

            // Step 2 - Fetch + clean log
            String rawLog = logFetcher.fetchLog(
                    payload.getJobName(), payload.getBuildNumber());
            if (rawLog.isBlank()) {
                rawLog = "Build failed. Log URL: " + payload.getLogUrl();
            }
            String cleanedLog = logCleaner.clean(rawLog);
            record.setRawLogSnippet(cleanedLog);
            buildRecordRepo.save(record);

            // Step 3 - RAG check before calling LLM
            RagSearchResult ragResult = ragService.searchSimilarFailures(cleanedLog);

            BuildAnalysisResponse response;

            if (ragResult.isHighMatch()) {
                // Skip LLM entirely — reuse past analysis
                log.info("RAG HIGH MATCH (score={}) — LLM call skipped",
                        String.format("%.2f", ragResult.getScore()));
                response = buildResponseFromRag(ragResult.getBestMatch());

            } else if (ragResult.isPartialMatch()) {
                // Call LLM but inject past context into prompt
                log.info("RAG PARTIAL MATCH (score={}) — enriching prompt",
                        String.format("%.2f", ragResult.getScore()));
                response = llmAnalysis.analyzeWithContext(
                        payload.getJobName(),
                        payload.getBuildNumber(),
                        cleanedLog,
                        ragResult.getAllMatches()).get();

            } else {
                // No RAG match — standard LLM call
                log.info("RAG NO MATCH — standard LLM call");
                response = llmAnalysis.analyze(
                        payload.getJobName(),
                        payload.getBuildNumber(),
                        cleanedLog).get();
            }

            // Step 4 - Save analysis to DB
            BuildAnalysis analysis = saveAnalysis(record, response);

            // Step 5 - Store embedding for future RAG searches
            ragService.storeAnalysisEmbedding(analysis);

            // Step 8 - Publish Kafka event
            kafkaProducer.publishAnalysisComplete(analysis);



            log.info("Done: {} #{} → {} {} (RAG: {})",
                    payload.getJobName(), payload.getBuildNumber(),
                    response.getFailureType(), response.getSeverity(),
                    ragResult.getMatchType());

        } catch (Exception e) {
            log.error("Failed to process build {} #{}: {}",
                    payload.getJobName(), payload.getBuildNumber(),
                    e.getMessage());
        }
    }

    // Convert RAG metadata → response object (no LLM needed)
    private BuildAnalysisResponse buildResponseFromRag(
            org.springframework.ai.document.Document doc) {
        Map<String, Object> meta = doc.getMetadata();
        return BuildAnalysisResponse.builder()
                .failureType(meta.get("failureType").toString())
                .rootCause("[RAG] " + meta.get("rootCause").toString())
                .suggestedFix(meta.get("suggestedFix").toString())
                .severity(meta.get("severity").toString())
                .confidenceScore(Integer.parseInt(
                        meta.get("confidenceScore").toString()))
                .llmParsedSuccessfully(true)
                .build();
    }

    @Transactional
    private BuildRecord saveBuildRecord(JenkinsWebhookPayload payload) {
        BuildRecord record = BuildRecord.builder()
                .jobName(payload.getJobName())
                .buildNumber(payload.getBuildNumber())
                .status(parseStatus(payload.getStatus()))
                .branch(payload.getBranch())
                .triggeredBy(payload.getTriggeredBy())
                .durationMs(payload.getDurationMs())
                .build();
        return buildRecordRepo.save(record);
    }

    @Transactional
    private BuildAnalysis saveAnalysis(BuildRecord record,
                                       BuildAnalysisResponse response) {
        BuildAnalysis analysis = BuildAnalysis.builder()
                .buildRecord(record)
                .failureType(parseFailureType(response.getFailureType()))
                .rootCause(response.getRootCause())
                .affectedComponent(response.getAffectedComponent())
                .stackTraceSummary(response.getStackTraceSummary())
                .suggestedFix(response.getSuggestedFix())
                .severity(parseSeverity(response.getSeverity()))
                .confidenceScore(response.getConfidenceScore())
                .llmParsedSuccessfully(response.getLlmParsedSuccessfully())
                .build();
        return buildAnalysisRepo.save(analysis);  // ← return instead of void
    }

    private BuildRecord.BuildStatus parseStatus(String status) {
        try {
            return BuildRecord.BuildStatus.valueOf(status);
        } catch (Exception e) {
            return BuildRecord.BuildStatus.FAILURE;
        }
    }

    private BuildAnalysis.FailureType parseFailureType(String failureType) {
        try {
            return BuildAnalysis.FailureType.valueOf(failureType);
        } catch (Exception e) {
            return BuildAnalysis.FailureType.UNKNOWN;
        }
    }

    private BuildAnalysis.Severity parseSeverity(String severity) {
        try {
            return BuildAnalysis.Severity.valueOf(severity);
        } catch (Exception e) {
            return BuildAnalysis.Severity.UNKNOWN;
        }
    }

}