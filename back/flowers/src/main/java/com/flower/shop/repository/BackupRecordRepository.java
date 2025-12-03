package com.flower.shop.repository;

import com.flower.shop.entity.BackupRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BackupRecordRepository extends JpaRepository<BackupRecord, Long> {
    
    List<BackupRecord> findAllByOrderByCreateTimeDesc();
    
    List<BackupRecord> findByStatusOrderByCreateTimeDesc(String status);
}