package com.flower.shop.repository;

import com.flower.shop.entity.SystemSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SystemSettingRepository extends JpaRepository<SystemSetting, Long> {

    // 根据组名查找设置
    List<SystemSetting> findByGroup(String group);

    // 根据key查找设置
    Optional<SystemSetting> findByKey(String key);
}