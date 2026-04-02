package com.shreyas.cicd_intelligence_platform.dto;

import lombok.Builder;
import lombok.Data;
import org.springframework.ai.document.Document;

import java.util.List;

@Data
@Builder
public class RagSearchResult {

    public enum MatchType { NO_MATCH, HIGH_MATCH, PARTIAL_MATCH }

    private MatchType matchType;
    private double score;
    private Document bestMatch;
    private List<Document> allMatches;

    public static RagSearchResult noMatch() {
        return RagSearchResult.builder()
                .matchType(MatchType.NO_MATCH)
                .score(0).build();
    }

    public static RagSearchResult highMatch(Document doc, double score) {
        return RagSearchResult.builder()
                .matchType(MatchType.HIGH_MATCH)
                .bestMatch(doc)
                .score(score).build();
    }

    public static RagSearchResult partialMatch(List<Document> docs, double score) {
        return RagSearchResult.builder()
                .matchType(MatchType.PARTIAL_MATCH)
                .allMatches(docs)
                .score(score).build();
    }

    public boolean isHighMatch()    { return matchType == MatchType.HIGH_MATCH; }
    public boolean isPartialMatch() { return matchType == MatchType.PARTIAL_MATCH; }
    public boolean isNoMatch()      { return matchType == MatchType.NO_MATCH; }
}