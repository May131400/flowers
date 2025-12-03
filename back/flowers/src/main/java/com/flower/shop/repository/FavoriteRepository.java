package com.flower.shop.repository;

import com.flower.shop.entity.Favorite;
import com.flower.shop.entity.Flower;
import com.flower.shop.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FavoriteRepository extends JpaRepository<Favorite, Integer> {

    // 根据用户和鲜花查找收藏
    Optional<Favorite> findByUserAndFlower(User user, Flower flower);

    // 检查是否已收藏
    boolean existsByUserAndFlower(User user, Flower flower);

    // 根据用户ID查找所有收藏的鲜花 - 使用 user.id
    @Query("SELECT f.flower FROM Favorite f WHERE f.user.id = :userId ORDER BY f.createdTime DESC")
    List<Flower> findFavoriteFlowersByUserId(@Param("userId") Long userId);

    // 根据用户ID查找收藏记录 - 使用 user.id
    @Query("SELECT f FROM Favorite f WHERE f.user.id = :userId ORDER BY f.createdTime DESC")
    List<Favorite> findByUserIdOrderByCreatedTimeDesc(@Param("userId") Long userId);

    // 删除收藏
    void deleteByUserAndFlower(User user, Flower flower);

    // 添加 UserService 需要的方法 - 使用 user.id
    @Query("SELECT COUNT(f) FROM Favorite f WHERE f.user.id = :userId")
    Long countByUserId(@Param("userId") Long userId);

    // 修改 FavoriteRepository.java 中的查询，使用 comments 表
    @Query(value = "SELECT " +
            "f.id, f.name, f.price, f.category, f.image_url, f.stock, f.description, " +
            "COALESCE(AVG(CASE WHEN c.parent_id IS NULL THEN c.rating ELSE NULL END), 0) as average_rating, " +  // 主评论平均分
            "COUNT(DISTINCT CASE WHEN c.parent_id IS NULL THEN c.id ELSE NULL END) as main_comment_count, " +  // 主评论数
            "COUNT(c.id) as total_comment_count " +  // 总评论数（包括回复）
            "FROM favorites fav " +
            "JOIN flowers f ON fav.flower_id = f.id " +
            "LEFT JOIN comments c ON f.id = c.flower_id " +
            "WHERE fav.user_id = :userId " +
            "GROUP BY f.id, f.name, f.price, f.category, f.image_url, f.stock, f.description " +
            "ORDER BY fav.created_time DESC", nativeQuery = true)
    List<Object[]> findFavoriteFlowersWithRatingsNative(@Param("userId") Long userId);
}