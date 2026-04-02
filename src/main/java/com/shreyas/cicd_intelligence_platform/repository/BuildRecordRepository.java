package com.shreyas.cicd_intelligence_platform.repository;

import com.shreyas.cicd_intelligence_platform.entity.BuildRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface BuildRecordRepository extends JpaRepository<BuildRecord, Long> {
    List<BuildRecord> findByJobName(String jobName);
    List<BuildRecord> findByStatus(BuildRecord.BuildStatus status);
}