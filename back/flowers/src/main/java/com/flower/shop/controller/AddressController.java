package com.flower.shop.controller;

import com.flower.shop.dto.AddressDTO;
import com.flower.shop.entity.Address;
import com.flower.shop.entity.User;
import com.flower.shop.service.AddressService;
import com.flower.shop.service.RegionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/user/address")
public class AddressController {

    @Autowired
    private AddressService addressService;

    @Autowired
    private RegionService regionService;

    // 获取省份列表
    @GetMapping("/regions/provinces")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getProvinces() {
        Map<String, Object> response = new HashMap<>();
        try {
            List<Map<String, String>> provinces = regionService.getProvinces();
            response.put("success", true);
            response.put("data", provinces);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", "获取省份数据失败");
        }
        return ResponseEntity.ok(response);
    }

    // 根据省份编码获取城市列表
    @GetMapping("/regions/cities")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getCities(@RequestParam String provinceCode) {
        Map<String, Object> response = new HashMap<>();
        try {
            List<Map<String, String>> cities = regionService.getCities(provinceCode);
            response.put("success", true);
            response.put("data", cities);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", "获取城市数据失败");
        }
        return ResponseEntity.ok(response);
    }

    // 根据城市编码获取区县列表
    @GetMapping("/regions/districts")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getDistricts(@RequestParam String cityCode) {
        Map<String, Object> response = new HashMap<>();
        try {
            List<Map<String, String>> districts = regionService.getDistricts(cityCode);
            response.put("success", true);
            response.put("data", districts);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", "获取区县数据失败");
        }
        return ResponseEntity.ok(response);
    }

    // 数据验证方法
    private boolean validateAddressData(String recipientName, String recipientPhone,
                                        String province, String city, String detailAddress) {
        if (recipientName == null || recipientName.trim().isEmpty() || recipientName.length() > 100) {
            return false;
        }
        // 手机号验证
        if (recipientPhone == null || !recipientPhone.matches("^1[3-9]\\d{9}$")) {
            return false;
        }

        if (province == null || province.trim().isEmpty()) {
            return false;
        }

        if (city == null || city.trim().isEmpty()) {
            return false;
        }

        if (detailAddress == null || detailAddress.trim().isEmpty() || detailAddress.length() > 200) {
            return false;
        }

        return true;
    }

    // 添加地址 - 优化版本
    @PostMapping("/add")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> addAddress(
            @RequestBody Map<String, Object> addressData,
            HttpSession session) {

        Map<String, Object> response = new HashMap<>();
        User user = (User) session.getAttribute("user");

        if (user == null) {
            response.put("success", false);
            response.put("message", "用户未登录");
            return ResponseEntity.ok(response);
        }

        try {
            String recipientName = (String) addressData.get("recipientName");
            String recipientPhone = (String) addressData.get("recipientPhone");
            String province = (String) addressData.get("province");
            String city = (String) addressData.get("city");
            String district = (String) addressData.get("district");
            String detailAddress = (String) addressData.get("detailAddress");
            Boolean isDefault = (Boolean) addressData.get("isDefault");

            if (isDefault == null) {
                isDefault = false;
            }

            // 使用新的验证方法
            if (!validateAddressData(recipientName, recipientPhone, province, city, detailAddress)) {
                response.put("success", false);
                response.put("message", "请输入有效的地址信息");
                return ResponseEntity.ok(response);
            }

            Address address = addressService.addAddress(user, recipientName, recipientPhone,
                    province, city, district, detailAddress, isDefault);

            response.put("success", true);
            response.put("message", "地址添加成功");
            response.put("address", new AddressDTO(address));

        } catch (Exception e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("message", "添加地址失败: " + e.getMessage());
        }
        return ResponseEntity.ok(response);
    }

    // 更新地址 - 优化版本
    @PostMapping("/update")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> updateAddress(
            @RequestBody Map<String, Object> addressData,
            HttpSession session) {

        Map<String, Object> response = new HashMap<>();
        User user = (User) session.getAttribute("user");

        if (user == null) {
            response.put("success", false);
            response.put("message", "用户未登录");
            return ResponseEntity.ok(response);
        }

        try {
            Long addressId = Long.valueOf(addressData.get("addressId").toString());
            String recipientName = (String) addressData.get("recipientName");
            String recipientPhone = (String) addressData.get("recipientPhone");
            String province = (String) addressData.get("province");
            String city = (String) addressData.get("city");
            String district = (String) addressData.get("district");
            String detailAddress = (String) addressData.get("detailAddress");
            Boolean isDefault = (Boolean) addressData.get("isDefault");

            if (isDefault == null) {
                isDefault = false;
            }

            // 使用新的验证方法
            if (!validateAddressData(recipientName, recipientPhone, province, city, detailAddress)) {
                response.put("success", false);
                response.put("message", "请输入有效的地址信息");
                return ResponseEntity.ok(response);
            }

            Address updatedAddress = addressService.updateAddress(addressId, user.getId(),
                    recipientName, recipientPhone, province, city, district, detailAddress, isDefault);

            if (updatedAddress != null) {
                response.put("success", true);
                response.put("message", "地址更新成功");
                response.put("address", new AddressDTO(updatedAddress));
            } else {
                response.put("success", false);
                response.put("message", "地址更新失败，地址不存在或无权操作");
            }

        } catch (Exception e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("message", "更新地址失败: " + e.getMessage());
        }

        return ResponseEntity.ok(response);
    }

    // 其他原有方法保持不变...
    // setDefaultAddress, deleteAddress, getAddressDetail, getUserAddresses 等方法
    // 只需要确保它们正常工作即可

    // 设置默认地址
    @PostMapping("/set-default")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> setDefaultAddress(
            @RequestBody Map<String, Object> requestData,
            HttpSession session) {

        Map<String, Object> response = new HashMap<>();
        User user = (User) session.getAttribute("user");

        if (user == null) {
            response.put("success", false);
            response.put("message", "用户未登录");
            return ResponseEntity.ok(response);
        }

        try {
            Long addressId = Long.valueOf(requestData.get("addressId").toString());
            boolean success = addressService.setDefaultAddress(addressId, user.getId());

            if (success) {
                response.put("success", true);
                response.put("message", "默认地址设置成功");
            } else {
                response.put("success", false);
                response.put("message", "设置默认地址失败");
            }

        } catch (Exception e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("message", "设置默认地址失败: " + e.getMessage());
        }

        return ResponseEntity.ok(response);
    }

    // 删除地址
    @PostMapping("/delete")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> deleteAddress(
            @RequestBody Map<String, Object> requestData,
            HttpSession session) {

        Map<String, Object> response = new HashMap<>();
        User user = (User) session.getAttribute("user");

        if (user == null) {
            response.put("success", false);
            response.put("message", "用户未登录");
            return ResponseEntity.ok(response);
        }

        try {
            Long addressId = Long.valueOf(requestData.get("addressId").toString());
            boolean success = addressService.deleteAddress(addressId, user.getId());

            if (success) {
                response.put("success", true);
                response.put("message", "地址删除成功");
            } else {
                response.put("success", false);
                response.put("message", "删除地址失败");
            }

        } catch (Exception e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("message", "删除地址失败: " + e.getMessage());
        }

        return ResponseEntity.ok(response);
    }

    // 获取地址详情
    @GetMapping("/detail")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getAddressDetail(
            @RequestParam Long addressId,
            HttpSession session) {

        Map<String, Object> response = new HashMap<>();
        User user = (User) session.getAttribute("user");

        if (user == null) {
            response.put("success", false);
            response.put("message", "用户未登录");
            return ResponseEntity.ok(response);
        }

        try {
            Optional<Address> addressOpt = addressService.getAddressById(addressId, user.getId());

            if (addressOpt.isPresent()) {
                Address address = addressOpt.get();
                response.put("success", true);
                response.put("data", new AddressDTO(address));
            } else {
                response.put("success", false);
                response.put("message", "地址不存在或无权访问");
            }

        } catch (Exception e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("message", "获取地址详情失败: " + e.getMessage());
        }

        return ResponseEntity.ok(response);
    }

    // 获取地址列表
    @GetMapping("/list")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getUserAddresses(HttpSession session) {
        Map<String, Object> response = new HashMap<>();
        User user = (User) session.getAttribute("user");

        if (user == null) {
            response.put("success", false);
            response.put("message", "用户未登录");
            return ResponseEntity.ok(response);
        }

        try {
            Optional<Address> defaultAddress = addressService.getDefaultAddress(user.getId());
            List<Address> otherAddresses = addressService.getOtherAddresses(user.getId());

            List<AddressDTO> allAddresses = new ArrayList<>();
            defaultAddress.ifPresent(address -> allAddresses.add(new AddressDTO(address)));
            otherAddresses.forEach(address -> allAddresses.add(new AddressDTO(address)));

            response.put("success", true);
            response.put("addresses", allAddresses);
        } catch (Exception e) {
            response.put("success", false);
            response.put("message", "获取地址列表失败");
        }

        return ResponseEntity.ok(response);
    }

    // 页面相关方法保持不变
    @ModelAttribute
    public void addAddressAttributes(Model model, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user != null) {
            Optional<Address> defaultAddress = addressService.getDefaultAddress(user.getId());
            defaultAddress.ifPresent(address ->
                    model.addAttribute("defaultAddress", new AddressDTO(address)));

            List<Address> otherAddresses = addressService.getOtherAddresses(user.getId());
            List<AddressDTO> otherAddressDTOs = otherAddresses.stream()
                    .map(AddressDTO::new)
                    .collect(Collectors.toList());
            model.addAttribute("otherAddresses", otherAddressDTOs);
        }
    }

    @GetMapping("/manage")
    public String addressManagementPage(Model model, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            return "redirect:/user/login";
        }

        Optional<Address> defaultAddress = addressService.getDefaultAddress(user.getId());
        defaultAddress.ifPresent(address ->
                model.addAttribute("defaultAddress", new AddressDTO(address)));

        List<Address> otherAddresses = addressService.getOtherAddresses(user.getId());
        List<AddressDTO> otherAddressDTOs = otherAddresses.stream()
                .map(AddressDTO::new)
                .collect(Collectors.toList());
        model.addAttribute("otherAddresses", otherAddressDTOs);

        return "address-management";
    }
}