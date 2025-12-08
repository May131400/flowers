package com.flower.shop.service;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.flower.shop.entity.User;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import javax.annotation.PostConstruct;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RegionService {

    private static final Logger logger = LoggerFactory.getLogger(RegionService.class);

    // 高德地图API配置
    private static final String AMAP_API_URL = "https://restapi.amap.com/v3/config/district";

    // 从配置文件中读取高德API密钥
    @Value("${amap.api.key:b8ed690149f60f88e9747e8309775390}")
    private String amapApiKey;

    // 本地缓存，避免重复请求 - 改为线程安全的ConcurrentHashMap
    private final Map<String, List<Map<String, String>>> regionCache = new ConcurrentHashMap<>();

    // 添加缓存时间记录
    private final Map<String, Long> cacheTime = new ConcurrentHashMap<>();
    private static final long CACHE_DURATION = 36000000; // 1小时缓存
    private static final long MAX_CACHE_SIZE = 100; // 最大缓存条目数

    // 添加静态默认数据
    private static final List<Map<String, String>> DEFAULT_PROVINCES = createDefaultProvinces();
    private static final Map<String, List<Map<String, String>>> DEFAULT_CITIES = createDefaultCities();
    private static final Map<String, List<Map<String, String>>> DEFAULT_DISTRICTS = createDefaultDistricts();

    // 添加单例RestTemplate
    private RestTemplate restTemplate;

    // 初始化RestTemplate
    @PostConstruct
    public void init() {
        this.restTemplate = new RestTemplate();
        // 预加载默认数据到缓存
        initializeCacheWithDefaultData();
    }

    /**
     * 使用默认数据初始化缓存
     */
    private void initializeCacheWithDefaultData() {
        try {
            // 预加载省份数据到缓存
            regionCache.put("provinces", DEFAULT_PROVINCES);
            cacheTime.put("provinces", System.currentTimeMillis());

            logger.info("预加载默认省份数据到缓存，共 {} 条", DEFAULT_PROVINCES.size());

        } catch (Exception e) {
            logger.error("初始化缓存失败", e);
        }
    }


    /**
     * 获取省份名称列表（简化版，用于前端选择）
     */
    public List<String> getProvinceNames() {
        List<Map<String, String>> provinces = getProvinces();
        List<String> names = new ArrayList<>(provinces.size());

        for (Map<String, String> province : provinces) {
            String name = province.get("name");
            if (StringUtils.isNotBlank(name)) {
                names.add(name);
            }
        }

        return names;
    }

    /**
     * 根据省份名称获取城市列表（优化版）
     */
    public List<String> getCitiesByProvinceName(String provinceName) {
        if (StringUtils.isBlank(provinceName)) {
            return Collections.emptyList();
        }

        // 先找到省份编码
        String provinceCode = findProvinceCodeByName(provinceName);
        if (StringUtils.isBlank(provinceCode)) {
            logger.warn("未找到省份对应的编码: {}", provinceName);
            return getBackupCitiesByProvinceName(provinceName);
        }

        return getCitiesByProvinceCode(provinceCode);
    }

    /**
     * 根据省份编码获取城市列表
     */
    public List<String> getCitiesByProvinceCode(String provinceCode) {
        String cacheKey = "cities_" + provinceCode;

        if (isCacheValid(cacheKey)) {
            logger.debug("从缓存获取城市数据，省份编码: {}", provinceCode);
            return extractNames(regionCache.get(cacheKey));
        }

        try {
            logger.info("开始获取城市数据，省份编码: {}", provinceCode);
            long startTime = System.currentTimeMillis();

            List<Map<String, String>> cities = getRegionsFromAmapWithRetry(provinceCode, "city");

            long costTime = System.currentTimeMillis() - startTime;
            logger.info("获取城市数据完成，耗时 {}ms，获取 {} 个城市", costTime, cities.size());

            // 更新缓存
            updateCache(cacheKey, cities);
            return extractNames(cities);

        } catch (Exception e) {
            logger.error("获取城市数据失败，省份编码: {}，使用备用数据", provinceCode, e);

            List<Map<String, String>> backupCities = getBackupCities(provinceCode);
            updateCache(cacheKey, backupCities);
            return extractNames(backupCities);
        }
    }

    /**
     * 根据城市名称获取区县列表
     */
    public List<String> getDistrictsByCityName(String cityName) {
        if (StringUtils.isBlank(cityName)) {
            return Collections.emptyList();
        }

        // 这里简化处理，实际应该通过API或本地映射查找城市编码
        // 为了性能，这里直接返回常用区县或空列表
        return getDefaultDistrictsByCityName(cityName);
    }

    /**
     * 带重试机制的高德API调用
     */
    private List<Map<String, String>> getRegionsFromAmapWithRetry(String keywords, String targetLevel) {
        int maxRetries = 2;
        int retryCount = 0;

        while (retryCount <= maxRetries) {
            try {
                return getRegionsFromAmap(keywords, targetLevel);
            } catch (Exception e) {
                retryCount++;
                if (retryCount > maxRetries) {
                    throw e;
                }
                logger.warn("高德API调用失败，第 {} 次重试...", retryCount);
                try {
                    Thread.sleep(500); // 等待500ms后重试
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("API调用被中断", ie);
                }
            }
        }

        throw new RuntimeException("高德API调用失败，已重试" + maxRetries + "次");
    }

    /**
     * 从高德地图API获取行政区划数据
     */
    private List<Map<String, String>> getRegionsFromAmap(String keywords, String targetLevel) {
        try {
            // 构建请求URL
            String url = String.format("%s?key=%s&keywords=%s&subdistrict=1&extensions=base",
                    AMAP_API_URL, amapApiKey, keywords);

            logger.debug("调用高德API: {}", url);

            ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);
            String responseBody = response.getBody();

            if (StringUtils.isBlank(responseBody)) {
                throw new RuntimeException("高德API返回空响应");
            }

            JSONObject data = JSONObject.parseObject(responseBody);

            // 检查API响应状态
            if (!"1".equals(data.getString("status"))) {
                String info = data.getString("info");
                logger.warn("高德API返回错误: {}", info);
                throw new RuntimeException("高德API返回错误: " + info);
            }

            JSONArray districts = data.getJSONArray("districts");
            if (districts == null || districts.isEmpty()) {
                return new ArrayList<>();
            }

            // 解析数据
            return parseAmapData(districts, targetLevel);

        } catch (Exception e) {
            logger.error("调用高德API失败: {}", e.getMessage());
            throw new RuntimeException("获取行政区划数据失败: " + e.getMessage());
        }
    }

    /**
     * 解析高德API返回的数据
     */
    private List<Map<String, String>> parseAmapData(JSONArray districts, String targetLevel) {
        List<Map<String, String>> regions = new ArrayList<>();

        for (int i = 0; i < districts.size(); i++) {
            JSONObject district = districts.getJSONObject(i);

            // 获取当前区域的级别
            String level = district.getString("level");
            String adcode = district.getString("adcode");
            String name = district.getString("name");

            // 如果当前区域就是目标级别，直接添加
            if (targetLevel.equals(level)) {
                Map<String, String> region = new HashMap<>();
                region.put("code", adcode);
                region.put("name", name);
                regions.add(region);
            }

            // 递归处理子区域
            JSONArray subDistricts = district.getJSONArray("districts");
            if (subDistricts != null && !subDistricts.isEmpty()) {
                regions.addAll(parseAmapData(subDistricts, targetLevel));
            }
        }

        return regions;
    }

    /**
     * 检查缓存是否有效
     */
    private boolean isCacheValid(String cacheKey) {
        if (!regionCache.containsKey(cacheKey)) {
            return false;
        }

        Long cachedTime = cacheTime.get(cacheKey);
        if (cachedTime == null) {
            return false;
        }

        long currentTime = System.currentTimeMillis();
        return (currentTime - cachedTime) < CACHE_DURATION;
    }

    /**
     * 更新缓存
     */
    private void updateCache(String key, List<Map<String, String>> data) {
        // 限制缓存大小
        if (regionCache.size() >= MAX_CACHE_SIZE) {
            removeOldestCache();
        }

        regionCache.put(key, data);
        cacheTime.put(key, System.currentTimeMillis());
    }

    /**
     * 移除最旧的缓存
     */
    private void removeOldestCache() {
        String oldestKey = null;
        Long oldestTime = Long.MAX_VALUE;

        for (Map.Entry<String, Long> entry : cacheTime.entrySet()) {
            if (!"provinces".equals(entry.getKey()) && entry.getValue() < oldestTime) {
                oldestTime = entry.getValue();
                oldestKey = entry.getKey();
            }
        }

        if (oldestKey != null) {
            regionCache.remove(oldestKey);
            cacheTime.remove(oldestKey);
            logger.debug("移除旧缓存: {}", oldestKey);
        }
    }

    /**
     * 从Map列表中提取名称
     */
    private List<String> extractNames(List<Map<String, String>> list) {
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> names = new ArrayList<>(list.size());
        for (Map<String, String> item : list) {
            String name = item.get("name");
            if (StringUtils.isNotBlank(name)) {
                names.add(name);
            }
        }
        return names;
    }

    /**
     * 根据省份名称查找省份编码
     */
    private String findProvinceCodeByName(String provinceName) {
        List<Map<String, String>> provinces = getProvinces();

        for (Map<String, String> province : provinces) {
            if (provinceName.equals(province.get("name"))) {
                return province.get("code");
            }
        }

        return null;
    }

    /**
     * 备用数据方法
     */
    private List<String> getBackupCitiesByProvinceName(String provinceName) {
        // 简化处理，返回常用城市
        switch (provinceName) {
            case "广东省":
                return Arrays.asList("广州市", "深圳市", "佛山市", "东莞市");
            case "江苏省":
                return Arrays.asList("南京市", "无锡市", "苏州市");
            case "浙江省":
                return Arrays.asList("杭州市", "宁波市", "温州市");
            case "北京市":
                return Collections.singletonList("北京市");
            case "上海市":
                return Collections.singletonList("上海市");
            case "天津市":
                return Collections.singletonList("天津市");
            case "重庆市":
                return Collections.singletonList("重庆市");
            default:
                return Arrays.asList("市辖区");
        }
    }

    private List<String> getDefaultDistrictsByCityName(String cityName) {
        switch (cityName) {
            case "北京市":
                return Arrays.asList("东城区", "西城区", "朝阳区", "海淀区", "丰台区", "石景山区");
            case "广州市":
                return Arrays.asList("天河区", "越秀区", "海珠区", "白云区", "荔湾区", "黄埔区");
            case "深圳市":
                return Arrays.asList("福田区", "南山区", "罗湖区", "宝安区", "龙岗区", "盐田区");
            case "上海市":
                return Arrays.asList("黄浦区", "徐汇区", "长宁区", "静安区", "普陀区", "虹口区");
            default:
                return Collections.singletonList("市辖区");
        }
    }

    // 创建默认省份数据
    private static List<Map<String, String>> createDefaultProvinces() {
        List<Map<String, String>> provinces = new ArrayList<>();

        String[][] provinceData = {
                {"110000", "北京市"}, {"120000", "天津市"}, {"130000", "河北省"},
                {"140000", "山西省"}, {"150000", "内蒙古自治区"}, {"210000", "辽宁省"},
                {"220000", "吉林省"}, {"230000", "黑龙江省"}, {"310000", "上海市"},
                {"320000", "江苏省"}, {"330000", "浙江省"}, {"340000", "安徽省"},
                {"350000", "福建省"}, {"360000", "江西省"}, {"370000", "山东省"},
                {"410000", "河南省"}, {"420000", "湖北省"}, {"430000", "湖南省"},
                {"440000", "广东省"}, {"450000", "广西壮族自治区"}, {"460000", "海南省"},
                {"500000", "重庆市"}, {"510000", "四川省"}, {"520000", "贵州省"},
                {"530000", "云南省"}, {"540000", "西藏自治区"}, {"610000", "陕西省"},
                {"620000", "甘肃省"}, {"630000", "青海省"}, {"640000", "宁夏回族自治区"},
                {"650000", "新疆维吾尔自治区"}
        };

        for (String[] data : provinceData) {
            Map<String, String> province = new HashMap<>();
            province.put("code", data[0]);
            province.put("name", data[1]);
            provinces.add(province);
        }

        return provinces;
    }

    // 创建默认城市数据
    private static Map<String, List<Map<String, String>>> createDefaultCities() {
        Map<String, List<Map<String, String>>> cities = new HashMap<>();

        // 北京市
        cities.put("110000", Arrays.asList(
                createStaticRegionItem("110100", "北京市")
        ));

        // 上海市
        cities.put("310000", Arrays.asList(
                createStaticRegionItem("310100", "上海市")
        ));

        // 天津市
        cities.put("120000", Arrays.asList(
                createStaticRegionItem("120100", "天津市")
        ));

        // 重庆市
        cities.put("500000", Arrays.asList(
                createStaticRegionItem("500100", "重庆市")
        ));

        // 广东省
        cities.put("440000", Arrays.asList(
                createStaticRegionItem("440100", "广州市"),
                createStaticRegionItem("440300", "深圳市"),
                createStaticRegionItem("440600", "佛山市"),
                createStaticRegionItem("441900", "东莞市")
        ));

        // 其他省份添加默认城市
        String[] otherProvinces = {"130000", "140000", "150000", "210000", "220000",
                "230000", "320000", "330000", "340000", "350000",
                "360000", "370000", "410000", "420000", "430000",
                "450000", "460000", "510000", "520000", "530000",
                "610000", "620000", "630000", "640000", "650000"};

        for (String provinceCode : otherProvinces) {
            cities.put(provinceCode, Arrays.asList(
                    createStaticRegionItem(provinceCode.substring(0, 4) + "00", "主要城市")
            ));
        }

        return cities;
    }

    // 创建默认区县数据
    private static Map<String, List<Map<String, String>>> createDefaultDistricts() {
        Map<String, List<Map<String, String>>> districts = new HashMap<>();

        // 北京市
        districts.put("110100", Arrays.asList(
                createStaticRegionItem("110101", "东城区"),
                createStaticRegionItem("110102", "西城区"),
                createStaticRegionItem("110105", "朝阳区"),
                createStaticRegionItem("110106", "丰台区"),
                createStaticRegionItem("110107", "石景山区"),
                createStaticRegionItem("110108", "海淀区")
        ));

        return districts;
    }

    private static Map<String, String> createStaticRegionItem(String code, String name) {
        Map<String, String> item = new HashMap<>();
        item.put("code", code);
        item.put("name", name);
        return item;
    }

    // 保持原有的备用数据方法
    private List<Map<String, String>> getBackupCities(String provinceCode) {
        return DEFAULT_CITIES.getOrDefault(provinceCode,
                Arrays.asList(createRegionItem(provinceCode.substring(0, 4) + "00", "市辖区")));
    }

    // 保持原有的工具方法...
    private Map<String, String> createRegionItem(String code, String name) {
        Map<String, String> item = new HashMap<>();
        item.put("code", code);
        item.put("name", name);
        return item;
    }

    /**
     * 根据地址编码解析为中文地址（优化版）
     */
    public String parseAddressToChinese(String address) {
        if (StringUtils.isBlank(address)) {
            return "";
        }

        // 快速检查：如果地址已经是中文格式，直接返回
        if (address.contains("省") || address.contains("市") || address.contains("区")) {
            return address;
        }

        try {
            // 分割地址部分
            String[] parts = address.split(" ");
            StringBuilder chineseAddress = new StringBuilder();

            for (String part : parts) {
                if (StringUtils.isNumeric(part) && part.length() == 6) {
                    // 快速查找区域名称
                    String name = findRegionNameByCodeFast(part);
                    chineseAddress.append(name).append(" ");
                } else {
                    // 这是详细地址，直接添加
                    chineseAddress.append(part).append(" ");
                }
            }

            return chineseAddress.toString().trim();

        } catch (Exception e) {
            logger.error("地址解析失败: {}", address, e);
            return address; // 解析失败返回原地址
        }
    }

    /**
     * 快速根据编码查找行政区划名称
     */
    private String findRegionNameByCodeFast(String code) {
        // 先尝试从缓存中查找
        for (List<Map<String, String>> regions : regionCache.values()) {
            for (Map<String, String> region : regions) {
                if (code.equals(region.get("code"))) {
                    return region.get("name");
                }
            }
        }

        // 缓存中没有，尝试从备用数据中查找
        String name = findInBackupDataFast(code);
        if (name != null) {
            return name;
        }

        // 都找不到，返回编码
        return code;
    }

    /**
     * 从备用数据中快速查找
     */
    private String findInBackupDataFast(String code) {
        // 查找省份
        for (Map<String, String> province : DEFAULT_PROVINCES) {
            if (code.equals(province.get("code"))) {
                return province.get("name");
            }
        }

        // 查找城市
        String provincePrefix = code.substring(0, 2) + "0000";
        List<Map<String, String>> cities = DEFAULT_CITIES.get(provincePrefix);
        if (cities != null) {
            for (Map<String, String> city : cities) {
                if (code.equals(city.get("code"))) {
                    return city.get("name");
                }
            }
        }

        // 查找区县
        String cityPrefix = code.substring(0, 4) + "00";
        List<Map<String, String>> districts = DEFAULT_DISTRICTS.get(cityPrefix);
        if (districts != null) {
            for (Map<String, String> district : districts) {
                if (code.equals(district.get("code"))) {
                    return district.get("name");
                }
            }
        }

        return null;
    }

    /**
     * 根据省份编码获取省份名称（优化版）
     */
    public String getProvinceNameByCode(String provinceCode) {
        if (provinceCode == null || provinceCode.trim().isEmpty()) {
            return null;
        }
        try {
            // 从省份列表中查找
            List<Map<String, String>> provinces = getProvinces();
            for (Map<String, String> province : provinces) {
                if (provinceCode.equals(province.get("code"))) {
                    return province.get("name");
                }
            }
            return provinceCode; // 如果找不到，返回原编码
        } catch (Exception e) {
            logger.error("获取省份名称失败，编码: {}", provinceCode, e);
            return provinceCode;
        }
    }

    /**
     * 根据城市编码获取城市名称（优化版）
     */
    public String getCityNameByCode(String cityCode) {
        if (cityCode == null || cityCode.trim().isEmpty()) {
            return null;
        }
        try {
            // 先确定省份编码（城市编码的前2位 + 0000）
            String provinceCode = cityCode.substring(0, 2) + "0000";
            // 获取该省份的所有城市
            List<Map<String, String>> cities = getCities(provinceCode);
            for (Map<String, String> city : cities) {
                if (cityCode.equals(city.get("code"))) {
                    return city.get("name");
                }
            }
            return cityCode;
        } catch (Exception e) {
            logger.error("获取城市名称失败，编码: {}", cityCode, e);
            return cityCode;
        }
    }

    /**
     * 根据区县编码获取区县名称（优化版）
     */
    public String getDistrictNameByCode(String districtCode) {
        if (districtCode == null || districtCode.trim().isEmpty()) {
            return null;
        }
        try {
            // 先确定城市编码（区县编码的前4位 + 00）
            String cityCode = districtCode.substring(0, 4) + "00";
            // 获取该城市的所有区县
            List<Map<String, String>> districts = getDistricts(cityCode);
            for (Map<String, String> district : districts) {
                if (districtCode.equals(district.get("code"))) {
                    return district.get("name");
                }
            }
            return districtCode;
        } catch (Exception e) {
            logger.error("获取区县名称失败，编码: {}", districtCode, e);
            return districtCode;
        }
    }

    /**
     * 将用户地址编码转换为中文地址（优化版）
     */
    public Map<String, String> convertRegionCodesToNames(User user) {
        Map<String, String> regionNames = new HashMap<>();

        try {
            // 现在数据库中存储的就是中文名称，直接返回
            regionNames.put("province", user.getProvince());
            regionNames.put("city", user.getCity());
            regionNames.put("district", user.getDistrict());
            // 为了兼容前端，同时返回编码（使用名称作为编码）
            regionNames.put("provinceCode", user.getProvince());
            regionNames.put("cityCode", user.getCity());
            regionNames.put("districtCode", user.getDistrict());

        } catch (Exception e) {
            logger.error("转换省市区编码失败", e);
            // 如果转换失败，返回原始值
            regionNames.put("province", user.getProvince());
            regionNames.put("city", user.getCity());
            regionNames.put("district", user.getDistrict());
            regionNames.put("provinceCode", user.getProvince());
            regionNames.put("cityCode", user.getCity());
            regionNames.put("districtCode", user.getDistrict());
        }

        return regionNames;
    }

    /**
     * 将地区名称转换为地区代码（优化版）
     */
    public Map<String, String> convertRegionNamesToCodes(String provinceName, String cityName, String districtName) {
        Map<String, String> result = new HashMap<>();

        try {
            // 获取所有省份
            List<Map<String, String>> provinces = getProvinces();
            for (Map<String, String> province : provinces) {
                if (provinceName != null && provinceName.equals(province.get("name"))) {
                    result.put("provinceCode", province.get("code"));
                    break;
                }
            }

            // 获取城市
            String provinceCode = result.get("provinceCode");
            if (provinceCode != null && cityName != null) {
                List<Map<String, String>> cities = getCities(provinceCode);
                for (Map<String, String> city : cities) {
                    if (cityName.equals(city.get("name"))) {
                        result.put("cityCode", city.get("code"));
                        break;
                    }
                }
            }

            // 获取区县
            String cityCode = result.get("cityCode");
            if (cityCode != null && districtName != null) {
                List<Map<String, String>> districts = getDistricts(cityCode);
                for (Map<String, String> district : districts) {
                    if (districtName.equals(district.get("name"))) {
                        result.put("districtCode", district.get("code"));
                        break;
                    }
                }
            }

        } catch (Exception e) {
            logger.error("转换地区名称到代码失败", e);
        }

        // 确保返回的map包含所有键
        result.putIfAbsent("provinceCode", "");
        result.putIfAbsent("cityCode", "");
        result.putIfAbsent("districtCode", "");

        return result;
    }

    // 保持原有的其他方法，但添加性能优化

    /**
     * 根据省份编码获取城市列表
     */
    public List<Map<String, String>> getCities(String provinceCode) {
        String cacheKey = "cities_" + provinceCode;

        if (regionCache.containsKey(cacheKey) && isCacheValid(cacheKey)) {
            return regionCache.get(cacheKey);
        }

        try {
            List<Map<String, String>> cities = getRegionsFromAmapWithRetry(provinceCode, "city");
            updateCache(cacheKey, cities);
            return cities;
        } catch (Exception e) {
            logger.error("获取城市数据失败，省份编码: {}", provinceCode, e);
            List<Map<String, String>> backupCities = getBackupCities(provinceCode);
            updateCache(cacheKey, backupCities);
            return backupCities;
        }
    }

    /**
     * 根据城市编码获取区县列表
     */
    public List<Map<String, String>> getDistricts(String cityCode) {
        String cacheKey = "districts_" + cityCode;

        if (regionCache.containsKey(cacheKey) && isCacheValid(cacheKey)) {
            return regionCache.get(cacheKey);
        }

        try {
            List<Map<String, String>> districts = getRegionsFromAmapWithRetry(cityCode, "district");
            updateCache(cacheKey, districts);
            return districts;
        } catch (Exception e) {
            logger.error("获取区县数据失败，城市编码: {}", cityCode, e);
            return getBackupDistricts(cityCode);
        }
    }

    /**
     * 备用区县数据
     */
    private List<Map<String, String>> getBackupDistricts(String cityCode) {
        return DEFAULT_DISTRICTS.getOrDefault(cityCode,
                Arrays.asList(createRegionItem(cityCode + "01", "市辖区")));
    }

    // 在RegionService类中添加以下方法

    /**
     * 获取所有省份（Map格式，兼容旧版）
     */
    public List<Map<String, String>> getProvinces() {
        String cacheKey = "provinces";

        if (isCacheValid(cacheKey)) {
            return regionCache.get(cacheKey);
        }

        try {
            List<Map<String, String>> provinces = getRegionsFromAmapWithRetry("100000", "province");
            updateCache(cacheKey, provinces);
            return provinces;
        } catch (Exception e) {
            updateCache(cacheKey, DEFAULT_PROVINCES);
            return DEFAULT_PROVINCES;
        }
    }

}