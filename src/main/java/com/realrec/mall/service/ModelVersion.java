package com.realrec.mall.service;

/**
 * 推荐服务版本：不同版本对应不同的三路融合权重。
 */
public record ModelVersion(String key, String name, String tagline,
                           double cf, double content, double hot,
                           String description) {

    public int getCfPercent() {
        return (int) Math.round(cf * 100);
    }

    public int getContentPercent() {
        return (int) Math.round(content * 100);
    }

    public int getHotPercent() {
        return (int) Math.round(hot * 100);
    }

    public String getWeightLabel() {
        return getCfPercent() + " / " + getContentPercent() + " / " + getHotPercent();
    }
}
