package com.flower.shop.service;

import com.flower.shop.entity.Category;
import com.flower.shop.entity.Flower;
import com.flower.shop.entity.FlowerStatus;
import com.flower.shop.repository.FlowerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Service
public class FlowerService {

    private static final Logger logger = LoggerFactory.getLogger(FlowerService.class);

    @Autowired
    private FlowerRepository flowerRepository;

    @Autowired
    private CategoryService categoryService; // 添加CategoryService依赖

    // ================== 用户端方法 ==================

    /**
     * 用户端：获取在售和售罄状态的鲜花列表
     */
    public Page<Flower> getAvailableFlowers(Pageable pageable) {
        try {
            List<FlowerStatus> availableStatuses = Arrays.asList(
                    FlowerStatus.AVAILABLE,
                    FlowerStatus.SOLD_OUT
            );
            return flowerRepository.findByStatusIn(availableStatuses, pageable);
        } catch (Exception e) {
            logger.error("获取可购买鲜花列表失败", e);
            return Page.empty(pageable);
        }
    }

    /**
     * 用户端：按分类获取在售和售罄状态的鲜花
     */
    public Page<Flower> getAvailableFlowersByCategory(String category, Pageable pageable) {
        try {
            List<FlowerStatus> availableStatuses = Arrays.asList(
                    FlowerStatus.AVAILABLE,
                    FlowerStatus.SOLD_OUT
            );
            logger.info("按分类查询在售和售罄状态鲜花，分类: {}, 状态列表: {}", category, availableStatuses);
            return flowerRepository.findByCategoryNameAndStatusIn(category, availableStatuses, pageable);
        } catch (Exception e) {
            logger.error("按分类获取可购买鲜花失败: category={}", category, e);
            return Page.empty(pageable);
        }
    }

    /**
     * 用户端：按分类ID获取在售和售罄状态的鲜花
     */
    public Page<Flower> getAvailableFlowersByCategoryId(Integer categoryId, Pageable pageable) {
        try {
            List<FlowerStatus> availableStatuses = Arrays.asList(
                    FlowerStatus.AVAILABLE,
                    FlowerStatus.SOLD_OUT
            );
            logger.info("按分类ID查询在售和售罄状态鲜花，分类ID: {}, 状态列表: {}", categoryId, availableStatuses);
            return flowerRepository.findByCategoryIdAndStatusIn(categoryId, availableStatuses, pageable);
        } catch (Exception e) {
            logger.error("按分类ID获取可购买鲜花失败: categoryId={}", categoryId, e);
            return Page.empty(pageable);
        }
    }

    /**
     * 用户端：搜索在售和售罄状态的鲜花
     */
    public Page<Flower> searchAvailableFlowers(String keyword, Pageable pageable) {
        try {
            List<FlowerStatus> availableStatuses = Arrays.asList(
                    FlowerStatus.AVAILABLE,
                    FlowerStatus.SOLD_OUT
            );
            logger.info("搜索在售和售罄状态鲜花，关键词: {}, 状态列表: {}", keyword, availableStatuses);
            return flowerRepository.searchByKeywordAndStatusIn(keyword, availableStatuses, pageable);
        } catch (Exception e) {
            logger.error("搜索可购买鲜花失败: keyword={}", keyword, e);
            return Page.empty(pageable);
        }
    }

    /**
     * 用户端：获取所有分类
     */
    public List<String> getAllCategories() {
        return flowerRepository.findDistinctCategories();
    }

    /**
     * 用户端：检查鲜花是否存在
     */
    public boolean existsById(Long id) {
        return flowerRepository.findById(id).isPresent();
    }

    /**
     * 用户端：获取在售鲜花列表（仅AVAILABLE状态）
     */
    public List<Flower> getActiveFlowersList() {
        try {
            return flowerRepository.findByStatus(FlowerStatus.AVAILABLE);
        } catch (Exception e) {
            logger.error("获取在售鲜花列表失败", e);
            return Collections.emptyList();
        }
    }

    public long countActiveFlowers() {
        try {
            return flowerRepository.countByStatus(FlowerStatus.AVAILABLE);
        } catch (Exception e) {
            logger.error("获取在售鲜花数量失败", e);
            return 0L;
        }
    }

    /**
     * 用户端：统计在售鲜花数量
     */
    public long getActiveFlowers() {
        return countActiveFlowers();
    }

    /**
     * 用户端：获取单个鲜花详情
     */
    public Optional<Flower> getFlowerById(Long id) {
        return flowerRepository.findByIdWithCategory(id);
    }

    // ================== 管理员端方法 ==================

    /**
     * 管理员端：获取所有鲜花（包括所有状态）
     */
    public List<Flower> getAllFlowers() {
        try {
            return flowerRepository.findAllWithCategory();
        } catch (Exception e) {
            logger.error("获取所有鲜花失败", e);
            return Collections.emptyList();
        }
    }

    /**
     * 管理员端：分页获取所有鲜花（包括所有状态）
     */
    public Page<Flower> getAllFlowers(Pageable pageable) {
        return flowerRepository.findAll(pageable);
    }

    public Page<Flower> getFlowersByCategory(String category, Pageable pageable) {
        return flowerRepository.findByCategoryName(category, pageable);
    }

    public Page<Flower> getFlowersByCategoryId(Integer categoryId, Pageable pageable) {
        return flowerRepository.findByCategoryId(categoryId, pageable);
    }

    public Page<Flower> searchFlowers(String keyword, Pageable pageable) {
        return flowerRepository.searchFlowers(keyword, pageable);
    }

    // ================== 公共方法 ==================

    public long getTotalFlowers() {
        try {
            return flowerRepository.count();
        } catch (Exception e) {
            logger.error("获取鲜花总数失败", e);
            return 0L;
        }
    }

    @Transactional
    public Flower save(Flower flower) {
        try {
            // 关键：确保Category是托管实体
            if (flower.getCategory() != null && flower.getCategory().getId() != null) {
                Category managedCategory = categoryService.getCategoryById(flower.getCategory().getId())
                        .orElseThrow(() -> new RuntimeException("分类不存在，ID: " + flower.getCategory().getId()));
                flower.setCategory(managedCategory);
            }
            return flowerRepository.save(flower);
        } catch (Exception e) {
            logger.error("保存鲜花失败", e);
            throw new RuntimeException("保存鲜花失败: " + e.getMessage());
        }
    }

    public long getActiveFlowerCount() {
        return countActiveFlowers();
    }

    public long getFlowerCount() {
        return getTotalFlowers();
    }

    public Optional<Flower> getFlowerByIdOrNull(Long id) {
        return flowerRepository.findById(id);
    }

    public Flower getFlowerByIdOrThrow(Long id) {
        return flowerRepository.findByIdWithCategory(id)
                .orElseThrow(() -> new RuntimeException("鲜花不存在，ID: " + id));
    }

    public Flower createFlower(Flower flower) {
        try {
            if (flower.getStatus() == null) {
                flower.setStatus(FlowerStatus.AVAILABLE);
            }
            return save(flower); // 使用修改后的save方法
        } catch (Exception e) {
            logger.error("创建鲜花失败", e);
            throw new RuntimeException("创建鲜花失败: " + e.getMessage());
        }
    }

    public Flower updateFlower(Flower flower) {
        try {
            if (!flowerRepository.findById(flower.getId()).isPresent()) {
                throw new RuntimeException("鲜花不存在，ID: " + flower.getId());
            }
            return save(flower); // 使用修改后的save方法
        } catch (Exception e) {
            logger.error("更新鲜花失败", e);
            throw new RuntimeException("更新鲜花失败: " + e.getMessage());
        }
    }

    public void deleteFlower(Long id) {
        try {
            if (!flowerRepository.findById(id).isPresent()) {
                throw new RuntimeException("鲜花不存在，ID: " + id);
            }
            flowerRepository.deleteById(id);
        } catch (Exception e) {
            logger.error("删除鲜花失败", e);
            throw new RuntimeException("删除鲜花失败: " + e.getMessage());
        }
    }

    public boolean isFavorite(Integer userId, Long flowerId) {
        return flowerRepository.findById(flowerId).isPresent();
    }

    public Optional<Flower> findById(Long id) {
        return getFlowerById(id);
    }

    public List<Flower> getFlowersByStatus(FlowerStatus status) {
        return flowerRepository.findByStatus(status);
    }

    @Transactional
    public Flower updateStock(Long flowerId, Long newStock) {
        Flower flower = getFlowerByIdOrThrow(flowerId);
        flower.setStock(newStock);
        return flowerRepository.save(flower);
    }

    @Transactional
    public Flower decreaseStock(Long flowerId, Integer quantity) {
        Flower flower = getFlowerByIdOrThrow(flowerId);
        if (flower.getStock() < quantity) {
            throw new RuntimeException("库存不足");
        }
        flower.setStock(flower.getStock() - quantity);
        return flowerRepository.save(flower);
    }

    @Transactional
    public Flower increaseStock(Long flowerId, Integer quantity) {
        Flower flower = getFlowerByIdOrThrow(flowerId);
        flower.setStock(flower.getStock() + quantity);
        return flowerRepository.save(flower);
    }
}