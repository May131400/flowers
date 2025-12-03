package com.flower.shop.repository;

import com.flower.shop.entity.Flower;
import com.flower.shop.entity.FlowerStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FlowerRepository extends JpaRepository<Flower, Long> {

    // 1. 修改方法 - 使用枚举参数
    List<Flower> findByStatus(FlowerStatus status);

    @Query("SELECT COUNT(f) FROM Flower f WHERE f.status = :status")
    long countByStatus(@Param("status") FlowerStatus status);

    // 2. 修改新增的用户端方法 - 使用枚举列表
    @Query("SELECT f FROM Flower f WHERE f.status IN :statuses")
    Page<Flower> findByStatusIn(@Param("statuses") List<FlowerStatus> statuses, Pageable pageable);

    // 修改：按分类名称和状态列表查询（使用category.name）
    @Query("SELECT f FROM Flower f WHERE f.category.name = :categoryName AND f.status IN :statuses")
    Page<Flower> findByCategoryNameAndStatusIn(@Param("categoryName") String categoryName,
                                               @Param("statuses") List<FlowerStatus> statuses,
                                               Pageable pageable);

    // 修改：按关键字和状态列表查询（使用category.name）
    @Query("SELECT f FROM Flower f WHERE (f.name LIKE %:keyword% OR f.category.name LIKE %:keyword% OR f.description LIKE %:keyword%) AND f.status IN :statuses")
    Page<Flower> searchByKeywordAndStatusIn(@Param("keyword") String keyword,
                                            @Param("statuses") List<FlowerStatus> statuses,
                                            Pageable pageable);

    // 其他方法保持不变
    @Query("SELECT f FROM Flower f WHERE f.name LIKE %:keyword% OR f.category.name LIKE %:keyword% OR f.description LIKE %:keyword%")
    List<Flower> searchFlowers(@Param("keyword") String keyword);

    @Query("SELECT DISTINCT f.category.name FROM Flower f WHERE f.category IS NOT NULL AND f.category.name IS NOT NULL")
    List<String> findDistinctCategories();

    Page<Flower> findAll(Pageable pageable);

    // 修改：按分类名称查询（使用category.name）
    @Query("SELECT f FROM Flower f WHERE f.category.name = :categoryName")
    Page<Flower> findByCategoryName(@Param("categoryName") String categoryName, Pageable pageable);

    // 修改：搜索方法（使用category.name）
    @Query("SELECT f FROM Flower f WHERE f.name LIKE %:keyword% OR f.category.name LIKE %:keyword% OR f.description LIKE %:keyword%")
    Page<Flower> searchFlowers(@Param("keyword") String keyword, Pageable pageable);

    // 在FlowerRepository中添加
    @Query("SELECT f.category.id, COUNT(f) FROM Flower f WHERE f.category.id IS NOT NULL GROUP BY f.category.id")
    List<Object[]> countFlowersByCategory();

    // 按分类ID统计数量
    @Query("SELECT COUNT(f) FROM Flower f WHERE f.category.id = :categoryId")
    Integer countByCategoryId(@Param("categoryId") Integer categoryId);

    // 新增：按分类ID分页查询（不带状态过滤）
    @Query("SELECT f FROM Flower f WHERE f.category.id = :categoryId")
    Page<Flower> findByCategoryId(@Param("categoryId") Integer categoryId, Pageable pageable);

    // 新增：按分类ID和状态列表分页查询（带状态过滤）
    @Query("SELECT f FROM Flower f WHERE f.category.id = :categoryId AND f.status IN :statuses")
    Page<Flower> findByCategoryIdAndStatusIn(@Param("categoryId") Integer categoryId,
                                             @Param("statuses") List<FlowerStatus> statuses,
                                             Pageable pageable);

    // 新增：按分类名称查询（兼容旧代码）
    default Page<Flower> findByCategory(String category, Pageable pageable) {
        return findByCategoryName(category, pageable);
    }

    // 新增：按分类和状态列表查询（兼容旧代码）
    default Page<Flower> findByCategoryAndStatusIn(String category, List<FlowerStatus> statuses, Pageable pageable) {
        return findByCategoryNameAndStatusIn(category, statuses, pageable);
    }

    // 新增：按分类ID查询所有（不分页）
    @Query("SELECT f FROM Flower f WHERE f.category.id = :categoryId")
    List<Flower> findByCategoryId(@Param("categoryId") Integer categoryId);
}