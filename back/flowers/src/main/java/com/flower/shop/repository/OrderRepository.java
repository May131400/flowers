package com.flower.shop.repository;

import com.flower.shop.entity.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    // 添加这个缺失的方法
    Optional<Order> findById(Long id);

    Optional<Order> findByOrderNumber(String orderNumber);

    // 根据用户ID统计订单数量
    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId")
    Long countByUserId(@Param("userId") Long userId);

    // 根据用户ID和状态统计订单数量
    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId AND o.status = :status")
    Long countByUserIdAndStatus(@Param("userId") Long userId, @Param("status") String status);

    // 统计预订订单数量（通过订单备注识别）
    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId AND o.note LIKE '%预订订单%'")
    Long countReservationOrdersByUserId(@Param("userId") Long userId);

    // 统计待支付订单数量
    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId AND o.status = '待支付'")
    Long countPendingOrdersByUserId(@Param("userId") Long userId);

    // 统计已支付订单数量
    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId AND o.status = '已支付'")
    Long countPaidOrdersByUserId(@Param("userId") Long userId);

    // 统计已发货订单数量
    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId AND o.status = '已发货'")
    Long countShippedOrdersByUserId(@Param("userId") Long userId);

    // 统计已完成订单数量
    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId AND o.status = '已完成'")
    Long countCompletedOrdersByUserId(@Param("userId") Long userId);

    // 根据用户ID查找订单
    @Query("SELECT o FROM Order o WHERE o.userId = :userId")
    List<Order> findByUserId(@Param("userId") Long userId);

    // 根据用户ID查找最近订单
    @Query("SELECT o FROM Order o WHERE o.userId = :userId ORDER BY o.createdTime DESC")
    List<Order> findRecentOrdersByUserId(@Param("userId") Long userId, Pageable pageable);

    // 根据用户ID查找订单并按创建时间降序排列
    @Query("SELECT o FROM Order o WHERE o.userId = :userId ORDER BY o.createdTime DESC")
    List<Order> findByUserIdOrderByCreatedTimeDesc(@Param("userId") Long userId);

    @Query("SELECT o FROM Order o WHERE o.userId = :userId AND o.status = :status ORDER BY o.createdTime DESC")
    List<Order> findByUserIdAndStatus(@Param("userId") Long userId, @Param("status") String status);

    // 分页查询 - 根据用户ID查找订单
    @Query("SELECT o FROM Order o WHERE o.userId = :userId ORDER BY o.createdTime DESC")
    List<Order> findByUserIdWithPagination(@Param("userId") Long userId, Pageable pageable);

    // 分页查询 - 根据用户ID和状态查找订单
    @Query("SELECT o FROM Order o WHERE o.userId = :userId AND o.status = :status ORDER BY o.createdTime DESC")
    List<Order> findByUserIdAndStatusWithPagination(@Param("userId") Long userId,
                                                    @Param("status") String status,
                                                    Pageable pageable);

    // 查找预订订单（通过订单备注识别）
    @Query("SELECT o FROM Order o WHERE o.userId = :userId AND o.note LIKE '%预订订单%' ORDER BY o.createdTime DESC")
    List<Order> findReservationOrdersByUserId(@Param("userId") Long userId);

    // 分页查找预订订单
    @Query("SELECT o FROM Order o WHERE o.userId = :userId AND o.note LIKE '%预订订单%' ORDER BY o.createdTime DESC")
    List<Order> findReservationOrdersByUserIdWithPagination(@Param("userId") Long userId, Pageable pageable);

    // 根据ID和用户ID查找订单
    @Query("SELECT o FROM Order o WHERE o.id = :id AND o.userId = :userId")
    Optional<Order> findByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    /**
     * 统计用户已取消订单数量
     */
    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId AND o.status = '已取消'")
    Long countCancelledOrdersByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID和已取消状态查询订单（分页）
     */
    @Query("SELECT o FROM Order o WHERE o.userId = :userId AND o.status = '已取消' ORDER BY o.createdTime DESC")
    List<Order> findByUserIdAndCancelledStatusWithPagination(@Param("userId") Long userId, Pageable pageable);

    /**
     * 统计用户已取消订单数量
     */
    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId AND o.status = '已取消'")
    Long countByUserIdAndCancelledStatus(@Param("userId") Long userId);

    // 在 OrderRepository 中添加以下方法

    /**
     * 根据创建时间范围统计订单数量
     */
    @Query("SELECT COUNT(o) FROM Order o WHERE o.createdTime BETWEEN :start AND :end")
    Long countByCreatedTimeBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /**
     * 根据支付状态查询订单
     */
    @Query("SELECT o FROM Order o WHERE o.paymentStatus IN :paymentStatuses")
    List<Order> findByPaymentStatusIn(@Param("paymentStatuses") List<String> paymentStatuses);

    /**
     * 根据支付状态和时间范围查询订单
     */
    @Query("SELECT o FROM Order o WHERE o.paymentStatus IN :paymentStatuses AND o.createdTime BETWEEN :start AND :end")
    List<Order> findByPaymentStatusInAndCreatedTimeBetween(@Param("paymentStatuses") List<String> paymentStatuses,
                                                           @Param("start") LocalDateTime start,
                                                           @Param("end") LocalDateTime end);

    /**
     * 根据时间范围和支付状态查询订单
     */
    @Query("SELECT o FROM Order o WHERE o.createdTime BETWEEN :start AND :end AND o.paymentStatus IN :paymentStatuses")
    List<Order> findByCreatedTimeBetweenAndPaymentStatusIn(@Param("start") LocalDateTime start,
                                                           @Param("end") LocalDateTime end,
                                                           @Param("paymentStatuses") List<String> paymentStatuses);

    /**
     * 根据备注统计订单数
     */
    @Query("SELECT COUNT(o) FROM Order o WHERE o.note LIKE %:keyword%")
    Long countByNoteContaining(@Param("keyword") String keyword);

    /**
     * 分页查询所有订单
     */
    @Query("SELECT o FROM Order o ORDER BY o.createdTime DESC")
    List<Order> findAllWithPagination(Pageable pageable);

    /**
     * 根据状态分页查询订单
     */
    @Query("SELECT o FROM Order o WHERE o.status = :status ORDER BY o.createdTime DESC")
    List<Order> findAllByStatusWithPagination(@Param("status") String status, Pageable pageable);

    /**
     * 根据关键词分页查询订单（搜索订单号、收货人、电话等）
     */
    @Query("SELECT o FROM Order o WHERE o.orderNumber LIKE %:keyword% OR o.recipientName LIKE %:keyword% OR o.recipientPhone LIKE %:keyword% OR o.shippingAddress LIKE %:keyword% ORDER BY o.createdTime DESC")
    List<Order> findAllByKeywordWithPagination(@Param("keyword") String keyword, Pageable pageable);

    /**
     * 根据状态和关键词分页查询订单
     */
    @Query("SELECT o FROM Order o WHERE o.status = :status AND (o.orderNumber LIKE %:keyword% OR o.recipientName LIKE %:keyword% OR o.recipientPhone LIKE %:keyword% OR o.shippingAddress LIKE %:keyword%) ORDER BY o.createdTime DESC")
    List<Order> findAllByStatusAndKeywordWithPagination(@Param("status") String status, @Param("keyword") String keyword, Pageable pageable);

    /**
     * 统计所有订单数量
     */
    @Query("SELECT COUNT(o) FROM Order o")
    Long countAll();

    /**
     * 根据状态统计订单数量
     */
    @Query("SELECT COUNT(o) FROM Order o WHERE o.status = :status")
    Long countAllByStatus(@Param("status") String status);

    /**
     * 根据关键词统计订单数量
     */
    @Query("SELECT COUNT(o) FROM Order o WHERE o.orderNumber LIKE %:keyword% OR o.recipientName LIKE %:keyword% OR o.recipientPhone LIKE %:keyword% OR o.shippingAddress LIKE %:keyword%")
    Long countAllByKeyword(@Param("keyword") String keyword);

    /**
     * 根据状态和关键词统计订单数量
     */
    @Query("SELECT COUNT(o) FROM Order o WHERE o.status = :status AND (o.orderNumber LIKE %:keyword% OR o.recipientName LIKE %:keyword% OR o.recipientPhone LIKE %:keyword% OR o.shippingAddress LIKE %:keyword%)")
    Long countAllByStatusAndKeyword(@Param("status") String status, @Param("keyword") String keyword);

    // 统计今日订单数
    @Query("SELECT COUNT(o) FROM Order o WHERE DATE(o.createdTime) = CURRENT_DATE")
    Long countTodayOrders();

    // 统计今日收入
    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE DATE(o.createdTime) = CURRENT_DATE AND o.status NOT IN ('pending', 'cancelled')")
    Double sumTodayRevenue();

    // 统计总收入
    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE o.status NOT IN ('pending', 'cancelled')")
    Double sumTotalRevenue();

    // OrderRepository 中需要添加的方法
    @Query("SELECT COUNT(o) FROM Order o WHERE DATE(o.createdTime) = :date AND o.status NOT IN ('cancelled')")
    Long countByDate(@Param("date") LocalDate date);

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE DATE(o.createdTime) = :date AND o.status NOT IN ('pending', 'cancelled')")
    Double sumRevenueByDate(@Param("date") LocalDate date);

    @Query("SELECT COUNT(o) FROM Order o WHERE YEAR(o.createdTime) = :year AND MONTH(o.createdTime) = :month AND o.status NOT IN ('cancelled')")
    Long countByMonth(@Param("year") int year, @Param("month") int month);

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE YEAR(o.createdTime) = :year AND MONTH(o.createdTime) = :month AND o.status NOT IN ('pending', 'cancelled')")
    Double sumRevenueByMonth(@Param("year") int year, @Param("month") int month);

    // 根据日期范围统计订单数
    @Query("SELECT COUNT(o) FROM Order o WHERE o.createdTime >= :startTime AND o.createdTime <= :endTime")
    Long countByDateRange(@Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);

    // 根据日期范围统计已支付的订单数（待处理订单）
    @Query("SELECT COUNT(o) FROM Order o WHERE o.status = 'paid' AND o.createdTime >= :startTime AND o.createdTime <= :endTime")
    Long countPaidOrdersByDateRange(@Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);

    // 根据日期范围统计收入
    @Query("SELECT SUM(o.totalAmount) FROM Order o WHERE o.paymentStatus = 'paid' AND o.createdTime >= :startTime AND o.createdTime <= :endTime")
    Double sumRevenueByDateRange(@Param("startTime") LocalDateTime startTime, @Param("endTime") LocalDateTime endTime);

    /**
     * 根据状态分页查询订单
     */
    @Query("SELECT o FROM Order o WHERE o.status = :status ORDER BY o.createdTime DESC")
    List<Order> findByStatusWithPagination(@Param("status") String status, Pageable pageable);

    /**
     * 统计指定状态的订单数量
     */
    @Query("SELECT COUNT(o) FROM Order o WHERE o.status = :status")
    Long countByStatus(@Param("status") String status);

    // 按状态统计
    Long countByUserIdAndStatusIn(Long userId, List<String> statuses);

    List<Order> findByStatus(String status);

    /**
     * 根据用户ID分页查询订单
     */
    @Query("SELECT o FROM Order o WHERE o.userId = :userId ORDER BY o.createdTime DESC")
    Page<Order> findByUserId(@Param("userId") Long userId, Pageable pageable);

    /**
     * 根据用户ID和状态分页查询订单
     */
    @Query("SELECT o FROM Order o WHERE o.userId = :userId AND o.status = :status ORDER BY o.createdTime DESC")
    Page<Order> findByUserIdAndStatus(@Param("userId") Long userId,
                                      @Param("status") String status,
                                      Pageable pageable);

    /**
     * 根据用户ID和状态列表分页查询订单
     */
    @Query("SELECT o FROM Order o WHERE o.userId = :userId AND o.status IN :statuses ORDER BY o.createdTime DESC")
    Page<Order> findByUserIdAndStatusIn(@Param("userId") Long userId,
                                        @Param("statuses") List<String> statuses,
                                        Pageable pageable);

    /**
     * 根据用户ID和备注内容查询订单数量
     */
    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId AND o.note LIKE %:keyword%")
    Long countByUserIdAndNoteContaining(@Param("userId") Long userId,
                                        @Param("keyword") String keyword);

    /**
     * 根据用户ID查询所有订单（不分页）- 改名为 findAllByUserId
     */
    @Query("SELECT o FROM Order o WHERE o.userId = :userId ORDER BY o.createdTime DESC")
    List<Order> findAllByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID和状态查询所有订单
     */
    @Query("SELECT o FROM Order o WHERE o.userId = :userId AND o.status = :status ORDER BY o.createdTime DESC")
    List<Order> findAllByUserIdAndStatus(@Param("userId") Long userId,
                                         @Param("status") String status);

    // ==================== 其他可能缺失的方法 ====================

    /**
     * 分页查询所有订单
     */
    @Query("SELECT o FROM Order o ORDER BY o.createdTime DESC")
    Page<Order> findAll(Pageable pageable);

    /**
     * 根据状态分页查询所有订单
     */
    @Query("SELECT o FROM Order o WHERE o.status = :status ORDER BY o.createdTime DESC")
    Page<Order> findByStatus(@Param("status") String status, Pageable pageable);

    /**
     * 根据用户ID统计各种状态的订单数量
     */
    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId AND o.status = '待支付'")
    Long countPendingByUserId(@Param("userId") Long userId);

    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId AND o.status = '已支付'")
    Long countPaidByUserId(@Param("userId") Long userId);

    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId AND o.status = '已发货'")
    Long countShippedByUserId(@Param("userId") Long userId);

    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId AND o.status = '已收货'")
    Long countReceivedByUserId(@Param("userId") Long userId);

    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId AND o.status = '已完成'")
    Long countCompletedByUserId(@Param("userId") Long userId);

    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId AND o.status = '已评价'")
    Long countReviewedByUserId(@Param("userId") Long userId);

    @Query("SELECT COUNT(o) FROM Order o WHERE o.userId = :userId AND o.status = '已取消'")
    Long countCancelledByUserId(@Param("userId") Long userId);

    // 查询用户的所有预订订单
    Page<Order> findByUserIdAndNoteContaining(Long userId, String noteKeyword, Pageable pageable);

    // 查询用户指定状态的预订订单
    Page<Order> findByUserIdAndStatusAndNoteContaining(Long userId, String status, String noteKeyword, Pageable pageable);

    // 查询用户的所有非预订订单
    Page<Order> findByUserIdAndNoteNotContaining(Long userId, String noteKeyword, Pageable pageable);

    // 查询用户指定状态的非预订订单
    Page<Order> findByUserIdAndStatusAndNoteNotContaining(Long userId, String status, String noteKeyword, Pageable pageable);
}