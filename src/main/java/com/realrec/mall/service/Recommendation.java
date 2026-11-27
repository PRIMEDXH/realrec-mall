package com.realrec.mall.service;

import com.realrec.mall.domain.Product;

public class Recommendation {

    private final Product product;
    private final double score;
    private final String channel;
    private final String reason;
    private final double cfScore;
    private final double contentScore;
    private final double hotScore;

    public Recommendation(Product product, double score, String channel, String reason,
                          double cfScore, double contentScore, double hotScore) {
        this.product = product;
        this.score = score;
        this.channel = channel;
        this.reason = reason;
        this.cfScore = cfScore;
        this.contentScore = contentScore;
        this.hotScore = hotScore;
    }

    public Product getProduct() { return product; }
    public double getScore() { return score; }
    public String getChannel() { return channel; }
    public String getReason() { return reason; }
    public double getCfScore() { return cfScore; }
    public double getContentScore() { return contentScore; }
    public double getHotScore() { return hotScore; }

    public int getMatchPercent() {
        return (int) Math.round(58 + Math.min(1.0, Math.max(0.0, score)) * 41);
    }

    public String getChannelLabel() {
        return switch (channel) {
            case "CF" -> "相似用户";
            case "CONTENT" -> "内容标签";
            case "HOT" -> "实时热度";
            case "COLD" -> "新客精选";
            default -> "综合推荐";
        };
    }

    public int getCfPercent() { return (int) Math.round(cfScore * 100); }
    public int getContentPercent() { return (int) Math.round(contentScore * 100); }
    public int getHotPercent() { return (int) Math.round(hotScore * 100); }
}
