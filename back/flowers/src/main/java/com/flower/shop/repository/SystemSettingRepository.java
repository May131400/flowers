package com.flower.shop.repository;

import com.flower.shop.entity.SystemSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SystemSettingRepository extends JpaRepository<SystemSetting, Long> {

    Optional<SystemSetting> findByKey(String key);

    List<SystemSetting> findBySettingGroup(String settingGroup);

    @Query("SELECT s FROM SystemSetting s WHERE s.settingGroup = :group")
    List<SystemSetting> findByGroup(@Param("group") String group);

    boolean existsByKey(String key);
}