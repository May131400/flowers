    package com.flower.shop.repository;

import com.flower.shop.entity.EmailVerificationCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface EmailVerificationCodeRepository extends JpaRepository<EmailVerificationCode, Long> {
    
    Optional<EmailVerificationCode> findByEmailAndCodeAndTypeAndUsedFalse(String email, String code, String type);
    
    @Query("SELECT e FROM EmailVerificationCode e WHERE e.email = :email AND e.type = :type AND e.used = false AND e.expiryTime > :now")
    Optional<EmailVerificationCode> findValidCode(@Param("email") String email, 
                                                   @Param("type") String type, 
                                                   @Param("now") LocalDateTime now);
    
    @Modifying
    @Query("UPDATE EmailVerificationCode e SET e.used = true WHERE e.email = :email AND e.type = :type AND e.used = false")
    void invalidateAllCodes(@Param("email") String email, @Param("type") String type);
    
    @Modifying
    @Query("DELETE FROM EmailVerificationCode e WHERE e.expiryTime < :date")
    int deleteExpiredCodes(@Param("date") LocalDateTime date);
}