package com.shreyas.cicd_intelligence_platform.service;

import com.shreyas.cicd_intelligence_platform.dto.RagSearchResult;
import com.shreyas.cicd_intelligence_platform.entity.BuildAnalysis;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class RagService {

    private final VectorStore vectorStore;

    private static final double HIGH_CONFIDENCE_THRESHOLD  = 0.80;
    private static final double LOW_CONFIDENCE_THRESHOLD   = 0.50;
    // Anything below this is treated as noise — ignore it
    private static final double MINIMUM_USEFUL_THRESHOLD   = 0.45;

    public void storeAnalysisEmbedding(BuildAnalysis analysis) {
        try {
            // Only store embeddings from successful LLM parses
            // Don't pollute vector store with fallback/garbage analyses
            if (analysis.getLlmParsedSuccessfully() != null
                    && !analysis.getLlmParsedSuccessfully()) {
                log.warn("Skipping embedding for buildRecordId={} " +
                                "— LLM parse failed, not storing bad data",
                        analysis.getBuildRecord().getId());
                return;
            }

            String textToEmbed = String.format(
                    "Failure: %s | Component: %s | Cause: %s | Fix: %s",
                    analysis.getFailureType(),
                    analysis.getAffectedComponent() != null
                            ? analysis.getAffectedComponent() : "unknown",
                    analysis.getRootCause(),
                    analysis.getSuggestedFix()
            );

            Map<String, Object> metadata = Map.of(
                    "buildRecordId",   String.valueOf(analysis.getBuildRecord().getId()),
                    "jobName",         analysis.getBuildRecord().getJobName(),
                    "failureType",     analysis.getFailureType().name(),
                    "severity",        analysis.getSeverity().name(),
                    "rootCause",       analysis.getRootCause(),
                    "suggestedFix",    analysis.getSuggestedFix(),
                    "confidenceScore", String.valueOf(analysis.getConfidenceScore())
            );

            Document doc = new Document(textToEmbed, metadata);
            vectorStore.add(List.of(doc));

            log.info("Stored embedding for buildRecordId={} failureType={}",
                    analysis.getBuildRecord().getId(),
                    analysis.getFailureType().name());

        } catch (Exception e) {
            log.error("Failed to store embedding: {}", e.getMessage());
        }
    }

    public RagSearchResult searchSimilarFailures(String cleanedLog) {
        try {
            // Don't search if log is basically empty
            if (cleanedLog == null || cleanedLog.isBlank()
                    || cleanedLog.length() < 50) {
                log.info("RAG: log too short/empty — skipping search");
                return RagSearchResult.noMatch();
            }

            List<Document> results = vectorStore.similaritySearch(
                    SearchRequest.builder()
                            .query(cleanedLog)
                            .topK(3)
                            .similarityThreshold(LOW_CONFIDENCE_THRESHOLD)
                            .build()
            );

            if (results.isEmpty()) {
                log.info("RAG: no similar failures found above threshold={}",
                        LOW_CONFIDENCE_THRESHOLD);
                return RagSearchResult.noMatch();
            }

            Document best = results.get(0);
            double score = extractSimilarityScore(best);

            log.info("RAG: found {} results, best similarity score={:.2f}",
                    results.size(), score);

            // KEY FIX — score 0.0 means embedding extraction failed
            // or vectors are not meaningful — treat as no match
            if (score < MINIMUM_USEFUL_THRESHOLD) {
                log.info("RAG: score {:.2f} below minimum threshold {} " +
                        "— treating as NO MATCH", score, MINIMUM_USEFUL_THRESHOLD);
                return RagSearchResult.noMatch();
            }

            if (score >= HIGH_CONFIDENCE_THRESHOLD) {
                log.info("RAG HIGH MATCH score={:.2f} — skipping LLM call", score);
                return RagSearchResult.highMatch(best, score);
            } else {
                log.info("RAG PARTIAL MATCH score={} — enriching LLM prompt",
                        String.format("%.2f", score));
                return RagSearchResult.partialMatch(results, score);
            }

        } catch (Exception e) {
            log.error("RAG search failed, falling back to LLM: {}", e.getMessage());
            return RagSearchResult.noMatch();
        }
    }

    private double extractSimilarityScore(Document doc) {
        try {
            // Spring AI PGVector stores similarity score directly
            // Try "score" key first, then fall back to distance calculation
            Object score = doc.getMetadata().get("score");
            if (score instanceof Double d) return d;
            if (score instanceof Float f) return f.doubleValue();
            if (score instanceof String s) return Double.parseDouble(s);

            // Fallback — some versions use "distance" (cosine distance)
            // similarity = 1 - distance
            Object distance = doc.getMetadata().get("distance");
            if (distance instanceof Double d) return 1.0 - d;
            if (distance instanceof Float f) return 1.0 - f.doubleValue();
            if (distance instanceof String s) return 1.0 - Double.parseDouble(s);

        } catch (Exception e) {
            log.warn("Could not extract score from document metadata: {}",
                    e.getMessage());
        }
        return 0.0;
    }
}