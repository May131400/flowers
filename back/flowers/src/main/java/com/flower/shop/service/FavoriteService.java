package com.flower.shop.service;

import com.flower.shop.entity.Favorite;
import com.flower.shop.entity.Flower;
import com.flower.shop.entity.User;
import com.flower.shop.repository.FavoriteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class FavoriteService {

    private static final Logger logger = LoggerFactory.getLogger(FavoriteService.class);

    @Autowired
    private FavoriteRepository favoriteRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // 切换收藏状态
    public boolean toggleFavorite(User user, Flower flower) {
        Optional<Favorite> existingFavorite = favoriteRepository.findByUserAndFlower(user, flower);

        if (existingFavorite.isPresent()) {
            // 如果已收藏，则取消收藏
            favoriteRepository.delete(existingFavorite.get());
            return false;
        } else {
            // 如果未收藏，则添加收藏
            Favorite favorite = new Favorite(user, flower);
            favoriteRepository.save(favorite);
            return true;
        }
    }

    // 检查是否已收藏
    public boolean isFavorite(User user, Flower flower) {
        return favoriteRepository.existsByUserAndFlower(user, flower);
    }

    // 获取用户的所有收藏鲜花 - 使用包含评分数据的新方法
    public List<Flower> getUserFavorites(Long userId) {
        try {
            logger.info("开始获取用户收藏列表，用户ID: {}", userId);

            // 使用包含评分数据的查询
            List<Object[]> results = favoriteRepository.findFavoriteFlowersWithRatingsNative(userId);

            // 调试：打印原始查询结果
            logger.info("原始查询结果数量: {}", results.size());
            for (int i = 0; i < results.size(); i++) {
                Object[] row = results.get(i);
                logger.info("原始数据 {}: ID={}, 名称={}, 价格={}, 平均分={}, 评论数={}",
                        i, row[0], row[1], row[2], row[7], row[8]);
            }

            List<Flower> flowers = mapToFlowers(results);

            logger.info("成功获取用户收藏列表，共 {} 个鲜花", flowers.size());

            // 调试日志：打印每个鲜花的评分信息
            for (Flower flower : flowers) {
                logger.info("最终鲜花数据 - ID: {}, 名称: {}, 平均分: {}, 评论数: {}",
                        flower.getId(), flower.getName(), flower.getAverageRating(), flower.getReviewCount());
            }

            return flowers;
        } catch (Exception e) {
            logger.error("获取收藏列表失败，用户ID: {}", userId, e);
            // 备用方案：使用原来的查询方法
            return favoriteRepository.findFavoriteFlowersByUserId(userId);
        }
    }

    // 将原生SQL查询结果映射到Flower对象 - 修改：使用getCategoryName()获取分类名
    private List<Flower> mapToFlowers(List<Object[]> results) {
        List<Flower> flowers = new ArrayList<>();

        for (Object[] row : results) {
            try {
                Flower flower = new Flower();
                // 映射基本字段
                flower.setId(((Number) row[0]).longValue());
                flower.setName((String) row[1]);
                flower.setPrice(((Number) row[2]).doubleValue());

                // 注意：这里需要根据实际的查询结果来调整
                // 如果查询结果返回的是分类名称，可以直接设置oldCategory
                // 如果返回的是分类ID，需要设置categoryId
                if (row[3] instanceof String) {
                    // 假设是分类名称
                    flower.setOldCategory((String) row[3]);
                } else if (row[3] instanceof Number) {
                    // 假设是分类ID，需要设置分类对象
                    Integer categoryId = ((Number) row[3]).intValue();
                    flower.setCategoryId(categoryId);
                }

                flower.setImageUrl((String) row[4]);

                // 修复：stock 是 Long 类型
                Number stockValue = (Number) row[5];
                flower.setStock(stockValue != null ? stockValue.longValue() : 0L);

                flower.setDescription((String) row[6]);

                // 映射评分字段
                Number avgRatingValue = (Number) row[7];

                // 根据查询返回的字段数量判断使用哪个评论数
                if (row.length > 9) {
                    // 使用精确查询的结果：row[8]是主评论数，row[9]是总评论数
                    Number totalCommentCountValue = (Number) row[9];
                    flower.setReviewCount(totalCommentCountValue != null ? totalCommentCountValue.intValue() : 0);
                } else {
                    // 使用简单查询的结果：row[8]是评论总数
                    Number reviewCountValue = (Number) row[8];
                    flower.setReviewCount(reviewCountValue != null ? reviewCountValue.intValue() : 0);
                }

                flower.setAverageRating(avgRatingValue != null ? avgRatingValue.doubleValue() : 0.0);

                flowers.add(flower);

                logger.debug("映射鲜花数据 - ID: {}, 名称: {}, 平均分: {}, 评论数: {}",
                        flower.getId(), flower.getName(), flower.getAverageRating(), flower.getReviewCount());

            } catch (Exception e) {
                logger.error("映射鲜花数据失败，行数据: {}", java.util.Arrays.toString(row), e);
            }
        }

        return flowers;
    }

    // 获取用户的收藏记录
    public List<Favorite> getUserFavoriteRecords(Long userId) {
        return favoriteRepository.findByUserIdOrderByCreatedTimeDesc(userId);
    }
}