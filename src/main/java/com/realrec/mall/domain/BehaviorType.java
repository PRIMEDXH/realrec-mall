package com.realrec.mall.domain;

public enum BehaviorType {
    VIEW("浏览", 0.35),
    CLICK("点击", 0.7),
    FAVORITE("收藏", 1.4),
    DISLIKE("不感兴趣", -1.0);

    private final String label;
    private final double weight;

    BehaviorType(String label, double weight) {
        this.label = label;
        this.weight = weight;
    }

    public String getLabel() { return label; }
    public double getWeight() { return weight; }
}
