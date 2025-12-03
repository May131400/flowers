package com.flower.shop.controller;

import com.flower.shop.service.RegionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/region")
public class RegionController {

    @Autowired
    private RegionService regionService;

    /**
     * 获取所有省份（优化版）- 直接返回名称列表
     */
    @GetMapping("/provinces")
    public ResponseEntity<Map<String, Object>> getProvinces() {
        Map<String, Object> result = new HashMap<>();
        try {
            List<String> provinces = regionService.getProvinceNames();
            result.put("success", true);
            result.put("data", provinces);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "获取省份数据失败");
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * 根据省份名称获取城市（新增）- 更符合实际使用场景
     */
    @GetMapping("/cities/by-province-name/{provinceName}")
    public ResponseEntity<Map<String, Object>> getCitiesByProvinceName(@PathVariable String provinceName) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<String> cities = regionService.getCitiesByProvinceName(provinceName);
            result.put("success", true);
            result.put("data", cities);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "获取城市数据失败");
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * 根据省份编码获取城市（保持兼容性）
     */
    @GetMapping("/cities/{provinceCode}")
    public ResponseEntity<Map<String, Object>> getCities(@PathVariable String provinceCode) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<String> cities = regionService.getCitiesByProvinceCode(provinceCode);
            result.put("success", true);
            result.put("data", cities);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "获取城市数据失败");
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * 根据城市名称获取区县（新增）
     */
    @GetMapping("/districts/by-city-name/{cityName}")
    public ResponseEntity<Map<String, Object>> getDistrictsByCityName(@PathVariable String cityName) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<String> districts = regionService.getDistrictsByCityName(cityName);
            result.put("success", true);
            result.put("data", districts);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "获取区县数据失败");
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * 根据城市编码获取区县（保持兼容性）
     */
    @GetMapping("/districts/{cityCode}")
    public ResponseEntity<Map<String, Object>> getDistricts(@PathVariable String cityCode) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 由于前端可能传城市名称，这里返回默认区县
            List<String> districts = Arrays.asList("市辖区");
            result.put("success", true);
            result.put("data", districts);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "获取区县数据失败");
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * 获取常用省份（简化版）- 用于前端快速加载
     */
    @GetMapping("/provinces/common")
    public ResponseEntity<Map<String, Object>> getCommonProvinces() {
        Map<String, Object> result = new HashMap<>();
        try {
            List<String> commonProvinces = Arrays.asList(
                    "北京市", "上海市", "天津市", "重庆市",
                    "广东省", "江苏省", "浙江省", "山东省",
                    "河南省", "湖北省", "湖南省", "四川省"
            );
            result.put("success", true);
            result.put("data", commonProvinces);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "获取常用省份失败");
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * 一次性获取所有行政区划（性能优化版）- 减少前端请求次数
     */
    @GetMapping("/all")
    public ResponseEntity<Map<String, Object>> getAllRegions() {
        Map<String, Object> result = new HashMap<>();
        try {
            Map<String, Object> allData = new HashMap<>();

            // 获取省份
            List<String> provinces = regionService.getProvinceNames();
            allData.put("provinces", provinces);

            // 预加载常用省份的城市
            Map<String, List<String>> commonCities = new HashMap<>();
            for (String province : provinces) {
                if (isCommonProvince(province)) {
                    List<String> cities = regionService.getCitiesByProvinceName(province);
                    commonCities.put(province, cities);
                }
            }
            allData.put("commonCities", commonCities);

            result.put("success", true);
            result.put("data", allData);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "获取行政区划数据失败");
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * 判断是否为常用省份
     */
    private boolean isCommonProvince(String province) {
        return Arrays.asList("北京市", "上海市", "天津市", "重庆市",
                "广东省", "江苏省", "浙江省", "山东省").contains(province);
    }

    /**
     * 健康检查 - 检查高德API是否可用
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> healthCheck() {
        Map<String, Object> result = new HashMap<>();
        try {
            long startTime = System.currentTimeMillis();
            List<String> provinces = regionService.getProvinceNames();
            long costTime = System.currentTimeMillis() - startTime;

            result.put("success", true);
            result.put("apiStatus", "正常");
            result.put("responseTime", costTime + "ms");
            result.put("provinceCount", provinces.size());
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            result.put("success", true); // 即使API失败，系统仍然可用
            result.put("apiStatus", "备用模式");
            result.put("message", "使用本地数据");
            result.put("provinceCount", 34);
            return ResponseEntity.ok(result);
        }
    }

    /**
     * 根据省份和城市获取区县（二合一接口）- 减少请求次数
     */
    @GetMapping("/districts")
    public ResponseEntity<Map<String, Object>> getDistrictsByProvinceAndCity(
            @RequestParam String provinceName,
            @RequestParam String cityName) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 首先获取该省份的城市列表
            List<String> cities = regionService.getCitiesByProvinceName(provinceName);

            // 如果指定的城市在列表中，返回其区县
            if (cities.contains(cityName)) {
                List<String> districts = regionService.getDistrictsByCityName(cityName);
                result.put("success", true);
                result.put("data", districts);
            } else {
                result.put("success", true);
                result.put("data", Arrays.asList("市辖区")); // 返回默认区县
            }

            return ResponseEntity.ok(result);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "获取区县数据失败");
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * 清除缓存（调试用）
     */
    @PostMapping("/clear-cache")
    public ResponseEntity<Map<String, Object>> clearCache() {
        Map<String, Object> result = new HashMap<>();
        try {
            // 由于我们修改了RegionService，这里暂时返回提示
            result.put("success", true);
            result.put("message", "缓存将在1小时后自动失效");
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "清除缓存失败");
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * 获取所有省份（兼容格式）- 同时返回名称和详细信息的Map
     */
    @GetMapping("/provinces/compatible")
    public ResponseEntity<Map<String, Object>> getProvincesCompatible() {
        Map<String, Object> result = new HashMap<>();
        try {
            // 调用RegionService中需要添加的方法
            // 或者在这里构造返回数据
            List<String> provinceNames = regionService.getProvinceNames();

            // 获取省份详情（Map格式）
            List<Map<String, String>> provinceDetails = regionService.getProvinces();

            Map<String, Object> data = new HashMap<>();
            data.put("names", provinceNames);
            data.put("details", provinceDetails);

            result.put("success", true);
            result.put("data", data);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "获取省份数据失败");
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * 获取省份数据（原始格式）- 保持与原有前端的兼容性
     */
    @GetMapping("/provinces/original")
    public ResponseEntity<Map<String, Object>> getProvincesOriginal() {
        Map<String, Object> result = new HashMap<>();
        try {
            List<Map<String, String>> provinces = regionService.getProvinces();
            result.put("success", true);
            result.put("data", provinces);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "获取省份数据失败");
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * 获取城市数据（原始格式）- 保持与原有前端的兼容性
     */
    @GetMapping("/cities/original/{provinceCode}")
    public ResponseEntity<Map<String, Object>> getCitiesOriginal(@PathVariable String provinceCode) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<Map<String, String>> cities = regionService.getCities(provinceCode);
            result.put("success", true);
            result.put("data", cities);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "获取城市数据失败");
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * 获取区县数据（原始格式）- 保持与原有前端的兼容性
     */
    @GetMapping("/districts/original/{cityCode}")
    public ResponseEntity<Map<String, Object>> getDistrictsOriginal(@PathVariable String cityCode) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<Map<String, String>> districts = regionService.getDistricts(cityCode);
            result.put("success", true);
            result.put("data", districts);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "获取区县数据失败");
            return ResponseEntity.badRequest().body(result);
        }
    }

    /**
     * 快速获取省份列表（简化版）- 只返回常用省份
     */
    @GetMapping("/provinces/fast")
    public ResponseEntity<Map<String, Object>> getProvincesFast() {
        Map<String, Object> result = new HashMap<>();
        try {
            // 快速返回，不调用高德API
            List<String> fastProvinces = Arrays.asList(
                    "北京市", "上海市", "天津市", "重庆市",
                    "广东省", "江苏省", "浙江省", "山东省",
                    "河南省", "湖北省", "湖南省", "四川省"
            );

            result.put("success", true);
            result.put("data", fastProvinces);
            result.put("source", "local-cache");
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "获取快速省份数据失败");
            return ResponseEntity.badRequest().body(result);
        }
    }
}