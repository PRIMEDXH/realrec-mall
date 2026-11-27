package com.realrec.mall.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

@Entity
@Table(name = "users", uniqueConstraints = @UniqueConstraint(columnNames = "username"))
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 32)
    private String username;

    @Column(nullable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false, length = 32)
    private String nickname;

    @Column(nullable = false, length = 16)
    private String avatarColor;

    @Column(nullable = false, length = 120)
    private String bio;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public User() {
    }

    public User(String username, String passwordHash, String nickname,
                String avatarColor, String bio, LocalDateTime createdAt) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.nickname = nickname;
        this.avatarColor = avatarColor;
        this.bio = bio;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getNickname() { return nickname; }
    public String getAvatarColor() { return avatarColor; }
    public String getBio() { return bio; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public void setAvatarColor(String avatarColor) { this.avatarColor = avatarColor; }
    public void setBio(String bio) { this.bio = bio; }
}
