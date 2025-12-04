package com.flower.shop.service;

import com.flower.shop.entity.Category;
import com.flower.shop.repository.CategoryRepository;
import com.flower.shop.repository.FlowerRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class CategoryService {

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private FlowerRepository flowerRepository;

    // 获取所有分类
    public List<Category> getAllCategories() {
        return categoryRepository.findAllByOrderBySortOrderAsc();
    }

    // 获取所有启用的分类
    public List<Category> getActiveCategories() {
        return categoryRepository.findByIsActiveTrueOrderBySortOrderAsc();
    }

    // 根据ID获取分类
    public Optional<Category> getCategoryById(Integer id) {
        return categoryRepository.findById(id);
    }

    // 根据名称获取分类
    public Optional<Category> getCategoryByName(String name) {
        return categoryRepository.findByName(name);
    }

    // 保存分类
    public Category saveCategory(Category category) {
        return categoryRepository.save(category);
    }

    // 删除分类
    @Transactional
    public void deleteCategory(Integer id) {
        categoryRepository.deleteById(id);
    }

    // 获取每个分类下的鲜花数量
    public Map<Integer, Integer> getFlowerCountsByCategory() {
        List<Object[]> results = flowerRepository.countFlowersByCategory();
        Map<Integer, Integer> counts = new HashMap<>();

        for (Object[] result : results) {
            Integer categoryId = (Integer) result[0];
            Long count = (Long) result[1];
            counts.put(categoryId, count != null ? count.intValue() : 0);
        }

        // 添加没有鲜花的分类
        List<Category> allCategories = getAllCategories();
        for (Category category : allCategories) {
            if (!counts.containsKey(category.getId())) {
                counts.put(category.getId(), 0);
            }
        }

        return counts;
    }

    // 获取指定分类的鲜花数量 - 使用新方法
    public Integer getFlowerCountByCategoryId(Integer categoryId) {
        try {
            Integer count = flowerRepository.countByCategoryId(categoryId);
            return count != null ? count : 0;
        } catch (Exception e) {
            // 如果查询失败，返回0
            return 0;
        }
    }

    // 批量获取分类
    public List<Category> getCategoriesByIds(List<Integer> ids) {
        return categoryRepository.findByIdIn(ids);
    }

}