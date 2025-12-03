package com.flower.shop.service;

import com.flower.shop.entity.Address;
import com.flower.shop.entity.User;
import com.flower.shop.repository.AddressRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class AddressService {

    @Autowired
    private AddressRepository addressRepository;

    private static final int MAX_ADDRESS_COUNT = 10;

    // 获取用户的所有地址
    public List<Address> getUserAddresses(Long userId) {
        return addressRepository.findByUserIdOrderByIsDefaultDescCreatedTimeDesc(userId);
    }

    // 获取用户的默认地址
    public Optional<Address> getDefaultAddress(Long userId) {
        return addressRepository.findByUserIdAndIsDefaultTrue(userId);
    }

    // 根据ID和用户ID获取地址
    public Optional<Address> getAddressById(Long id, Long userId) {
        return addressRepository.findByIdAndUserId(id, userId);
    }

    // 添加地址
    @Transactional
    public Address addAddress(User user, String recipientName, String recipientPhone,
                              String province, String city, String district,
                              String detailAddress, Boolean isDefault) {
        // 验证地址数量限制
        int addressCount = addressRepository.countByUserId(user.getId());
        if (addressCount >= MAX_ADDRESS_COUNT) {
            throw new RuntimeException("收货地址数量已达到上限(" + MAX_ADDRESS_COUNT + "个)");
        }

        // 如果是设置为默认地址，先清除其他默认地址
        if (isDefault) {
            addressRepository.clearDefaultAddresses(user.getId());
        }

        Address address = new Address(user.getId(), recipientName, recipientPhone,
                province, city, district, detailAddress, isDefault);
        return addressRepository.save(address);
    }

    // 更新地址
    @Transactional
    public Address updateAddress(Long addressId, Long userId, String recipientName,
                                 String recipientPhone, String province, String city,
                                 String district, String detailAddress, Boolean isDefault) {
        Optional<Address> optionalAddress = addressRepository.findByIdAndUserId(addressId, userId);
        if (optionalAddress.isPresent()) {
            Address address = optionalAddress.get();

            // 如果是设置为默认地址，先清除其他默认地址
            if (isDefault && !address.getIsDefault()) {
                addressRepository.clearDefaultAddresses(userId);
            }

            address.setRecipientName(recipientName);
            address.setRecipientPhone(recipientPhone);
            address.setProvince(province);
            address.setCity(city);
            address.setDistrict(district);
            address.setDetailAddress(detailAddress);
            address.setIsDefault(isDefault);

            return addressRepository.save(address);
        }
        return null;
    }

    // 设置默认地址
    @Transactional
    public boolean setDefaultAddress(Long addressId, Long userId) {
        try {
            // 先清除该用户的所有默认地址
            addressRepository.clearDefaultAddresses(userId);

            // 设置新的默认地址
            int updated = addressRepository.setDefaultAddress(addressId, userId);
            return updated > 0;
        } catch (Exception e) {
            throw new RuntimeException("设置默认地址失败: " + e.getMessage());
        }
    }

    // 删除地址
    @Transactional
    public boolean deleteAddress(Long addressId, Long userId) {
        try {
            Optional<Address> optionalAddress = addressRepository.findByIdAndUserId(addressId, userId);
            if (optionalAddress.isPresent()) {
                Address address = optionalAddress.get();

                // 如果是默认地址，删除后需要设置一个新的默认地址
                boolean wasDefault = address.getIsDefault();

                addressRepository.delete(address);

                // 如果删除的是默认地址，且还有其他地址，设置第一个为默认
                if (wasDefault) {
                    List<Address> remainingAddresses = getUserAddresses(userId);
                    if (!remainingAddresses.isEmpty()) {
                        Address newDefault = remainingAddresses.get(0);
                        newDefault.setIsDefault(true);
                        addressRepository.save(newDefault);
                    }
                }
                return true;
            }
            return false;
        } catch (Exception e) {
            throw new RuntimeException("删除地址失败: " + e.getMessage());
        }
    }

    // 获取非默认地址
    public List<Address> getOtherAddresses(Long userId) {
        List<Address> allAddresses = getUserAddresses(userId);
        // 使用 stream 过滤掉默认地址
        return allAddresses.stream()
                .filter(address -> !address.getIsDefault())
                .collect(Collectors.toList());
    }

}