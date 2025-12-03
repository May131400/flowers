package com.flower.shop.repository;

import com.flower.shop.entity.Reservation;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    // 根据用户ID查找预订，按创建时间降序排列
    List<Reservation> findByUserIdOrderByCreatedTimeDesc(Long userId);

    // 根据状态查找用户预订
    List<Reservation> findByUserIdAndStatusOrderByCreatedTimeDesc(Long userId, String status);

    // 计算某鲜花在特定日期的总预订数量
    @Query("SELECT SUM(r.quantity) FROM Reservation r WHERE r.flowerId = :flowerId AND r.reservationDate = :date AND r.status IN ('pending', 'confirmed')")
    Integer sumReservedQuantityByFlowerAndDate(@Param("flowerId") Long flowerId, @Param("date") LocalDate date);

    // 查找需要处理的预订（配送日期为今天）
    @Query("SELECT r FROM Reservation r WHERE r.reservationDate = :today AND r.status = 'confirmed'")
    List<Reservation> findTodayReservations(@Param("today") LocalDate today);

    // 根据日期范围和状态查找预订
    @Query("SELECT r FROM Reservation r WHERE r.reservationDate BETWEEN :startDate AND :endDate AND r.status = :status ORDER BY r.reservationDate ASC")
    List<Reservation> findByReservationDateBetweenAndStatus(@Param("startDate") LocalDate startDate,
                                                            @Param("endDate") LocalDate endDate,
                                                            @Param("status") String status);

    // 根据鲜花ID和状态查找预订
    List<Reservation> findByFlowerIdAndStatus(Long flowerId, String status);

    // 根据订单ID查找单个预订
    Optional<Reservation> findFirstByOrderId(Long orderId);

    /**
     * 查找预订ID为null的记录
     */
    List<Reservation> findByReservationIdIsNull();

    /**
     * 根据订单ID查找预订记录
     */
    List<Reservation> findByOrderId(Long orderId);

    /**
     * 分页查询所有预订记录
     */
    @Query("SELECT r FROM Reservation r ORDER BY r.createdTime DESC")
    List<Reservation> findAllWithPagination(Pageable pageable);

    /**
     * 根据状态分页查询预订记录
     */
    @Query("SELECT r FROM Reservation r WHERE r.status = :status ORDER BY r.createdTime DESC")
    List<Reservation> findByStatusWithPagination(@Param("status") String status, Pageable pageable);

    /**
     * 统计所有预订记录数量
     */
    @Query("SELECT COUNT(r) FROM Reservation r")
    Long countAll();

    /**
     * 根据状态统计预订记录数量
     */
    @Query("SELECT COUNT(r) FROM Reservation r WHERE r.status = :status")
    Long countByStatus(@Param("status") String status);


}