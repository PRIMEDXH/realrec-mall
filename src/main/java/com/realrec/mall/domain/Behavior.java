package com.realrec.mall.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "behaviors", indexes = {
        @Index(name = "idx_behavior_user_time", columnList = "userId,createdAt"),
        @Index(name = "idx_behavior_product", columnList = "productId"),
        @Index(name = "idx_behavior_time", columnList = "createdAt")
})
public class Behavior {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private Long productId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private BehaviorType type;

    @Column(nullable = false, length = 24)
    private String source;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public Behavior() {
    }

    public Behavior(Long userId, Long productId, BehaviorType type, String source, LocalDateTime createdAt) {
        this.userId = userId;
        this.productId = productId;
        this.type = type;
        this.source = source;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Long getProductId() { return productId; }
    public BehaviorType getType() { return type; }
    public String getSource() { return source; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
