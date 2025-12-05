package com.flower.shop.repository;

import com.flower.shop.entity.SystemLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SystemLogRepository extends JpaRepository<SystemLog, Long>, JpaSpecificationExecutor<SystemLog> {

    // 基础查询
    Page<SystemLog> findByLevelAndCreateTimeAfter(String level, LocalDateTime createTime, Pageable pageable);
    Page<SystemLog> findAllByCreateTimeAfter(LocalDateTime createTime, Pageable pageable);

    // 搜索查询
    Page<SystemLog> findByMessageContainingAndCreateTimeAfter(String keyword, LocalDateTime createTime, Pageable pageable);
    Page<SystemLog> findByLevelAndMessageContainingAndCreateTimeAfter(String level, String keyword, LocalDateTime createTime, Pageable pageable);

    // 统计查询
    long countByLevelAndCreateTimeAfter(String level, LocalDateTime createTime);
    long countByCreateTimeAfter(LocalDateTime createTime);
    long countByCreateTimeBetween(LocalDateTime start, LocalDateTime end);

    // 模块统计（修正这个方法）
    @Query("SELECT l.module, COUNT(l) as cnt FROM SystemLog l " +
            "WHERE l.createTime >= :createTime AND l.module IS NOT NULL " +
            "GROUP BY l.module " +
            "ORDER BY cnt DESC")
    List<Object[]> findTopModulesByCreateTimeAfter(@Param("createTime") LocalDateTime createTime, Pageable pageable);

    // 导出查询
    List<SystemLog> findByCreateTimeAfterOrderByCreateTimeDesc(LocalDateTime createTime);
    List<SystemLog> findByMessageContainingAndCreateTimeAfterOrderByCreateTimeDesc(String keyword, LocalDateTime createTime);
    List<SystemLog> findByLevelAndCreateTimeAfterOrderByCreateTimeDesc(String level, LocalDateTime createTime);
    List<SystemLog> findByLevelAndMessageContainingAndCreateTimeAfterOrderByCreateTimeDesc(String level, String keyword, LocalDateTime createTime);

    // 时间查询
    List<SystemLog> findByCreateTimeBefore(LocalDateTime createTime);

    // 删除操作
    @Modifying
    @Transactional
    @Query("DELETE FROM SystemLog l WHERE l.id IN :ids")
    int deleteByIdIn(@Param("ids") List<Long> ids);

    @Modifying
    @Transactional
    @Query("DELETE FROM SystemLog l WHERE l.createTime < :beforeTime")
    int deleteByCreateTimeBefore(@Param("beforeTime") LocalDateTime beforeTime);

    @Modifying
    @Transactional
    @Query("DELETE FROM SystemLog l WHERE l.level = :level AND l.createTime < :beforeTime")
    int deleteByLevelAndCreateTimeBefore(@Param("level") String level, @Param("beforeTime") LocalDateTime beforeTime);

    @Modifying
    @Transactional
    @Query("DELETE FROM SystemLog l WHERE l.module = :module AND l.createTime < :beforeTime")
    int deleteByModuleAndCreateTimeBefore(@Param("module") String module, @Param("beforeTime") LocalDateTime beforeTime);

    @Modifying
    @Transactional
    @Query("DELETE FROM SystemLog l WHERE l.level = :level AND l.module = :module AND l.createTime < :beforeTime")
    int deleteByLevelAndModuleAndCreateTimeBefore(@Param("level") String level, @Param("module") String module,
                                                  @Param("beforeTime") LocalDateTime beforeTime);
}