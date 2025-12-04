package com.flower.shop.service;

import com.flower.shop.entity.Category;
import com.flower.shop.entity.Favorite;
import com.flower.shop.entity.Flower;
import com.flower.shop.entity.User;
import com.flower.shop.repository.CategoryRepository;  // 添加这个导入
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
    private CategoryRepository categoryRepository;  // 添加CategoryRepository

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CategoryService categoryService;  // 或者使用CategoryService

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

                // 修复第1处：处理分类信息
                Category category = null;
                Integer categoryId = null;

                // 判断row[3]是什么类型的数据
                if (row[3] != null) {
                    if (row[3] instanceof Number) {
                        // 如果是数字，应该是category_id
                        categoryId = ((Number) row[3]).intValue();
                    } else if (row[3] instanceof String) {
                        // 如果是字符串，可能是category_id的字符串形式或者分类名
                        try {
                            categoryId = Integer.parseInt((String) row[3]);
                        } catch (NumberFormatException e) {
                            // 如果是分类名，我们需要查找对应的ID
                            String categoryName = (String) row[3];
                            // 尝试通过名称查找分类
                            Optional<Category> categoryOpt = categoryRepository.findByName(categoryName);
                            if (categoryOpt.isPresent()) {
                                category = categoryOpt.get();
                            }
                        }
                    }
                }

                // 如果有categoryId但没有category对象，尝试获取
                if (categoryId != null && category == null) {
                    try {
                        Optional<Category> categoryOpt = categoryRepository.findById(categoryId);
                        if (categoryOpt.isPresent()) {
                            category = categoryOpt.get();
                        } else {
                            // 如果没有找到，创建一个最小化的Category对象
                            category = new Category(categoryId);
                            // 如果需要名称，可以尝试获取
                            // category.setName("未知分类");
                        }
                    } catch (Exception e) {
                        logger.warn("获取分类信息失败，ID: {}", categoryId, e);
                        category = new Category(categoryId);
                    }
                }

                // 设置分类到flower
                if (category != null) {
                    flower.setCategory(category);
                } else {
                    // 如果没有分类信息，设置一个默认分类
                    Category defaultCategory = new Category(1);
                    defaultCategory.setName("玫瑰"); // 默认设为玫瑰分类
                    flower.setCategory(defaultCategory);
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

                logger.debug("映射鲜花数据 - ID: {}, 名称: {}, 分类: {}, 平均分: {}, 评论数: {}",
                        flower.getId(), flower.getName(), flower.getCategoryName(),
                        flower.getAverageRating(), flower.getReviewCount());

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