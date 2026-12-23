package com.realrec.mall.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class RecommendationResult {

    private final List<Recommendation> items;
    private final long latencyMs;
    private final boolean coldStart;
    private final Map<String, Long> channelCounts;
    private final LocalDateTime generatedAt;

    public RecommendationResult(List<Recommendation> items, long latencyMs, boolean coldStart,
                                Map<String, Long> channelCounts, LocalDateTime generatedAt) {
        this.items = items;
        this.latencyMs = latencyMs;
        this.coldStart = coldStart;
        this.channelCounts = channelCounts;
        this.generatedAt = generatedAt;
    }

    public List<Recommendation> getItems() { return items; }
    public long getLatencyMs() { return latencyMs; }
    public boolean isColdStart() { return coldStart; }
    public Map<String, Long> getChannelCounts() { return channelCounts; }
    public LocalDateTime getGeneratedAt() { return generatedAt; }
    public String getGeneratedLabel() {
        return generatedAt.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"));
    }

    public long getChannelCount(String channel) {
        return channelCounts.getOrDefault(channel, 0L);
    }

    public int getChannelShare(String channel) {
        if (items == null || items.isEmpty()) {
            return 0;
        }
        return (int) Math.round(getChannelCount(channel) * 100.0 / items.size());
    }
}
