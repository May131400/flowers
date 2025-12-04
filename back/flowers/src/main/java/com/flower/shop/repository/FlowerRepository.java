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
import java.util.Optional;

@Repository
public interface FlowerRepository extends JpaRepository<Flower, Long> {

    // ================== 基础方法 ==================
    List<Flower> findByStatus(FlowerStatus status);
    long countByStatus(FlowerStatus status);

    // ================== 分页查询（关键：都不使用FETCH）==================

    // 1. findByStatusIn - 确保不使用FETCH
    @Query(value = "SELECT f FROM Flower f WHERE f.status IN :statuses",
            countQuery = "SELECT COUNT(f) FROM Flower f WHERE f.status IN :statuses")
    Page<Flower> findByStatusIn(@Param("statuses") List<FlowerStatus> statuses, Pageable pageable);

    // 2. findByCategoryNameAndStatusIn
    @Query(value = "SELECT f FROM Flower f WHERE f.category.name = :categoryName AND f.status IN :statuses",
            countQuery = "SELECT COUNT(f) FROM Flower f WHERE f.category.name = :categoryName AND f.status IN :statuses")
    Page<Flower> findByCategoryNameAndStatusIn(@Param("categoryName") String categoryName,
                                               @Param("statuses") List<FlowerStatus> statuses,
                                               Pageable pageable);

    // 3. findByCategoryIdAndStatusIn - 添加这个方法
    @Query(value = "SELECT f FROM Flower f WHERE f.category.id = :categoryId AND f.status IN :statuses",
            countQuery = "SELECT COUNT(f) FROM Flower f WHERE f.category.id = :categoryId AND f.status IN :statuses")
    Page<Flower> findByCategoryIdAndStatusIn(@Param("categoryId") Integer categoryId,
                                             @Param("statuses") List<FlowerStatus> statuses,
                                             Pageable pageable);

    // 4. searchByKeywordAndStatusIn
    @Query(value = "SELECT f FROM Flower f WHERE (f.name LIKE %:keyword% OR f.description LIKE %:keyword%) AND f.status IN :statuses",
            countQuery = "SELECT COUNT(f) FROM Flower f WHERE (f.name LIKE %:keyword% OR f.description LIKE %:keyword%) AND f.status IN :statuses")
    Page<Flower> searchByKeywordAndStatusIn(@Param("keyword") String keyword,
                                            @Param("statuses") List<FlowerStatus> statuses,
                                            Pageable pageable);

    // 5. 管理员端查询
    @Override
    @Query(value = "SELECT f FROM Flower f",
            countQuery = "SELECT COUNT(f) FROM Flower f")
    Page<Flower> findAll(Pageable pageable);

    @Query(value = "SELECT f FROM Flower f WHERE f.category.name = :categoryName",
            countQuery = "SELECT COUNT(f) FROM Flower f WHERE f.category.name = :categoryName")
    Page<Flower> findByCategoryName(@Param("categoryName") String categoryName, Pageable pageable);

    @Query(value = "SELECT f FROM Flower f WHERE f.category.id = :categoryId",
            countQuery = "SELECT COUNT(f) FROM Flower f WHERE f.category.id = :categoryId")
    Page<Flower> findByCategoryId(@Param("categoryId") Integer categoryId, Pageable pageable);

    @Query(value = "SELECT f FROM Flower f WHERE f.name LIKE %:keyword% OR f.description LIKE %:keyword%",
            countQuery = "SELECT COUNT(f) FROM Flower f WHERE f.name LIKE %:keyword% OR f.description LIKE %:keyword%")
    Page<Flower> searchFlowers(@Param("keyword") String keyword, Pageable pageable);

    // ================== 不分页查询（可以使用FETCH）==================
    // 注意：这些方法只用于不分页的场景

    @Query("SELECT f FROM Flower f LEFT JOIN FETCH f.category WHERE f.id = :id")
    Optional<Flower> findByIdWithCategory(@Param("id") Long id);

    @Query("SELECT f FROM Flower f LEFT JOIN FETCH f.category")
    List<Flower> findAllWithCategory();

    @Query("SELECT f FROM Flower f WHERE f.name LIKE %:keyword% OR f.description LIKE %:keyword%")
    List<Flower> searchFlowersList(@Param("keyword") String keyword);

    @Query("SELECT f FROM Flower f WHERE f.category.id = :categoryId")
    List<Flower> findByCategoryIdList(@Param("categoryId") Integer categoryId);

    // ================== 统计方法 ==================

    @Query("SELECT f.category.id, COUNT(f) FROM Flower f WHERE f.category.id IS NOT NULL GROUP BY f.category.id")
    List<Object[]> countFlowersByCategory();

    @Query("SELECT COUNT(f) FROM Flower f WHERE f.category.id = :categoryId")
    Integer countByCategoryId(@Param("categoryId") Integer categoryId);

    @Query("SELECT DISTINCT f.category.name FROM Flower f WHERE f.category IS NOT NULL")
    List<String> findDistinctCategories();


    default Page<Flower> findByCategoryAndStatusIn(String category, List<FlowerStatus> statuses, Pageable pageable) {
        return findByCategoryNameAndStatusIn(category, statuses, pageable);
    }
}