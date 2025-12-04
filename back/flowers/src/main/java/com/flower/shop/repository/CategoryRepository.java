package com.flower.shop.repository;

import com.flower.shop.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Integer> {

    // 按排序序号升序排列
    @Query("SELECT c FROM Category c ORDER BY c.sortOrder ASC")
    List<Category> findAllByOrderBySortOrderAsc();

    // 获取启用的分类，按排序序号升序
    @Query("SELECT c FROM Category c WHERE c.isActive = true ORDER BY c.sortOrder ASC")
    List<Category> findByIsActiveTrueOrderBySortOrderAsc();

    // 根据名称查找
    Optional<Category> findByName(String name);

    // 判断分类是否存在
    boolean existsByName(String name);

    // 根据ID列表查询分类
    List<Category> findByIdIn(List<Integer> ids);
}