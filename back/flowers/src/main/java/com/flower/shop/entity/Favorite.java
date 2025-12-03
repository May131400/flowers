package com.flower.shop.entity;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.time.LocalDateTime;

@Setter
@Getter
@Entity
@Table(name = "favorites", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"user_id", "flower_id"})
})
public class Favorite {
    // getter 和 setter
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
    @ManyToOne
    @JoinColumn(name = "flower_id", nullable = false)
    private Flower flower;
    @Column(name = "created_time")
    private LocalDateTime createdTime = LocalDateTime.now();

    // 构造方法
    public Favorite() {}

    public Favorite(User user, Flower flower) {
        this.user = user;
        this.flower = flower;
    }

}