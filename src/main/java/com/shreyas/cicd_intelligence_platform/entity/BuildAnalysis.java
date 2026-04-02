package com.shreyas.cicd_intelligence_platform.entity;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "build_analyses")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BuildAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "build_record_id", nullable = false)
    @JsonIgnoreProperties("analysis")
    private BuildRecord buildRecord;

    @Enumerated(EnumType.STRING)
    private FailureType failureType;

    @Column(columnDefinition = "TEXT")
    private String rootCause;

    private String affectedComponent;

    @Column(columnDefinition = "TEXT")
    private String stackTraceSummary;

    @Column(columnDefinition = "TEXT")
    private String suggestedFix;

    @Enumerated(EnumType.STRING)
    private Severity severity;

    private Integer confidenceScore;
    private Boolean llmParsedSuccessfully;

    @Column(nullable = false)
    private LocalDateTime analyzedAt;

    @PrePersist
    public void prePersist() {
        this.analyzedAt = LocalDateTime.now();
    }

    public enum FailureType {
        COMPILATION,
        TEST,
        DEPENDENCY,
        CONFIG,
        NETWORK,
        PERMISSION,
        OOM,        // ← add this
        UNKNOWN
    }

    public enum Severity {
        LOW, MEDIUM, HIGH, CRITICAL, UNKNOWN
    }
}