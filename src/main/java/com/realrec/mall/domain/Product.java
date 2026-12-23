package com.realrec.mall.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(nullable = false, length = 32)
    private String categoryKey;

    @Column(nullable = false, length = 32)
    private String category;

    @Column(nullable = false, length = 200)
    private String tags;

    @Column(nullable = false)
    private double price;

    @Column(nullable = false)
    private double originalPrice;

    @Column(nullable = false, length = 600)
    private String description;

    @Column(nullable = false)
    private double rating;

    @Column(nullable = false)
    private int sales;

    @Column(nullable = false, length = 16)
    private String color;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public Product() {
    }

    public Product(String name, String categoryKey, String category, String tags,
                   double price, double originalPrice, String description,
                   double rating, int sales, String color, LocalDateTime createdAt) {
        this.name = name;
        this.categoryKey = categoryKey;
        this.category = category;
        this.tags = tags;
        this.price = price;
        this.originalPrice = originalPrice;
        this.description = description;
        this.rating = rating;
        this.sales = sales;
        this.color = color;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCategoryKey() { return categoryKey; }
    public String getCategory() { return category; }
    public String getTags() { return tags; }
    public java.util.List<String> getTagList() {
        if (tags == null || tags.isBlank()) {
            return java.util.List.of();
        }
        return java.util.Arrays.stream(tags.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
    public double getPrice() { return price; }
    public double getOriginalPrice() { return originalPrice; }
    public String getDescription() { return description; }
    public double getRating() { return rating; }
    public int getSales() { return sales; }
    public String getColor() { return color; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setName(String name) { this.name = name; }
    public void setCategoryKey(String categoryKey) { this.categoryKey = categoryKey; }
    public void setCategory(String category) { this.category = category; }
    public void setTags(String tags) { this.tags = tags; }
    public void setPrice(double price) { this.price = price; }
    public void setOriginalPrice(double originalPrice) { this.originalPrice = originalPrice; }
    public void setDescription(String description) { this.description = description; }
    public void setRating(double rating) { this.rating = rating; }
    public void setSales(int sales) { this.sales = sales; }
    public void setColor(String color) { this.color = color; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
