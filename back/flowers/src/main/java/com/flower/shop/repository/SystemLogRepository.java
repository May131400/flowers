package com.flower.shop.repository;

import com.flower.shop.entity.SystemLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;  // 确保这行存在
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SystemLogRepository extends JpaRepository<SystemLog, Long> {

    @Query("SELECT l FROM SystemLog l WHERE " +
            "(:level IS NULL OR :level = 'all' OR l.level = :level) " +
            "AND l.createTime >= :startTime " +
            "ORDER BY l.createTime DESC")
    Page<SystemLog> findRecentLogs(@Param("level") String level,
                                   @Param("startTime") LocalDateTime startTime,
                                   Pageable pageable);

    @Query("SELECT COUNT(l) FROM SystemLog l WHERE " +
            "(:level = 'all' OR l.level = :level) AND " +
            "l.createTime >= CURRENT_TIMESTAMP - FUNCTION('HOUR', :hours)")
    long countByLevelAndHours(@Param("level") String level,
                              @Param("hours") int hours);
}