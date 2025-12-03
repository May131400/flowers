package com.flower.shop.service;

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
import java.util.stream.Collectors;

@Service
public class FlowerService {

    private static final Logger logger = LoggerFactory.getLogger(FlowerService.class);

    @Autowired
    private FlowerRepository flowerRepository;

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
            logger.info("查询在售和售罄状态鲜花，状态列表: {}", availableStatuses);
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
            return flowerRepository.findByCategoryAndStatusIn(category, availableStatuses, pageable);
        } catch (Exception e) {
            logger.error("按分类获取可购买鲜花失败: category={}", category, e);
            return Page.empty(pageable);
        }
    }

    /**
     * 用户端：按分类ID获取在售和售罄状态的鲜花（新增方法）
     */
    public Page<Flower> getAvailableFlowersByCategoryId(Integer categoryId, Pageable pageable) {
        try {
            List<FlowerStatus> availableStatuses = Arrays.asList(
                    FlowerStatus.AVAILABLE,
                    FlowerStatus.SOLD_OUT
            );
            logger.info("按分类ID查询在售和售罄状态鲜花，分类ID: {}, 状态列表: {}", categoryId, availableStatuses);
            // 假设flowerRepository有findByCategoryIdAndStatusIn方法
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
     * 用户端：获取单个鲜花详情
     */
    public Optional<Flower> getFlowerById(Long id) {
        return flowerRepository.findById(id);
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

    // ================== 管理员端方法 ==================

    /**
     * 管理员端：获取所有鲜花（包括所有状态）
     */
    public List<Flower> getAllFlowers() {
        try {
            return flowerRepository.findAll();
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

    /**
     * 管理员端：按分类获取所有状态鲜花
     */
    public Page<Flower> getFlowersByCategory(String category, Pageable pageable) {
        return flowerRepository.findByCategory(category, pageable);
    }

    /**
     * 管理员端：按分类ID获取所有状态鲜花（新增方法）
     */
    public Page<Flower> getFlowersByCategoryId(Integer categoryId, Pageable pageable) {
        return flowerRepository.findByCategoryId(categoryId, pageable);
    }

    /**
     * 管理员端：搜索所有状态鲜花
     */
    public Page<Flower> searchFlowers(String keyword, Pageable pageable) {
        return flowerRepository.searchFlowers(keyword, pageable);
    }

    /**
     * 管理员端：带筛选条件的查询 - 新增支持分类ID筛选
     */
    public List<Flower> findFlowersWithFilters(String search, String category, Integer categoryId, String status, String stockFilter) {
        List<Flower> allFlowers = getAllFlowers();

        return allFlowers.stream()
                .filter(flower -> {
                    if (search != null && !search.trim().isEmpty()) {
                        String keyword = search.toLowerCase();
                        return flower.getName().toLowerCase().contains(keyword) ||
                                (flower.getDescription() != null && flower.getDescription().toLowerCase().contains(keyword));
                    }
                    return true;
                })
                .filter(flower -> {
                    // 同时支持旧分类名和新分类ID筛选
                    if (category != null && !category.trim().isEmpty()) {
                        return category.equals(flower.getCategoryName());
                    }
                    if (categoryId != null) {
                        return categoryId.equals(flower.getCategoryId());
                    }
                    return true;
                })
                .filter(flower -> {
                    if (status != null && !status.trim().isEmpty()) {
                        try {
                            FlowerStatus filterStatus = FlowerStatus.fromDbValue(status);
                            return filterStatus.equals(flower.getStatus());
                        } catch (IllegalArgumentException e) {
                            return false;
                        }
                    }
                    return true;
                })
                .filter(flower -> {
                    if (stockFilter != null && !stockFilter.trim().isEmpty()) {
                        Long stock = flower.getStock();
                        if (stock == null) return false;

                        switch (stockFilter) {
                            case "low":
                                return stock < 10;
                            case "normal":
                                return stock >= 10 && stock <= 100;
                            case "out":
                                return stock == 0;
                            default:
                                return true;
                        }
                    }
                    return true;
                })
                .collect(Collectors.toList());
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

    public Flower save(Flower flower) {
        try {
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
        return flowerRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("鲜花不存在，ID: " + id));
    }

    public Flower createFlower(Flower flower) {
        try {
            if (flower.getStatus() == null) {
                flower.setStatus(FlowerStatus.AVAILABLE);
            }
            return flowerRepository.save(flower);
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
            return flowerRepository.save(flower);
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