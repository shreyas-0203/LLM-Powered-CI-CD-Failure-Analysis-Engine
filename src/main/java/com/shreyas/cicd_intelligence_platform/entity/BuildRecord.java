package com.shreyas.cicd_intelligence_platform.entity;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "build_records")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BuildRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String jobName;

    @Column(nullable = false)
    private Integer buildNumber;

    @Enumerated(EnumType.STRING)
    private BuildStatus status;

    private String branch;
    private String triggeredBy;
    private Long durationMs;

    @Column(columnDefinition = "TEXT")
    private String rawLogSnippet;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @OneToOne(mappedBy = "buildRecord", cascade = CascadeType.ALL)
    @JsonIgnoreProperties("buildRecord")
    private BuildAnalysis analysis;

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
    }

    public enum BuildStatus {
        SUCCESS, FAILURE, UNSTABLE, ABORTED
    }
}