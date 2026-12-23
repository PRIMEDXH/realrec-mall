package com.realrec.mall.util;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;

/**
 * 推荐业务日期工具类。
 *
 * <p>需求来源：《实时推荐引擎平台 需求规格说明书》第 4.3 节日志与时间窗口（REQ-REC-006）。
 * 推荐服务需要按“近 N 天行为窗口”统计点击、收藏与曝光，首页实验报表按自然日聚合。</p>
 */
public final class DateUtils {

    public static final String ISO_PATTERN = "yyyy-MM-dd";

    private DateUtils() {
    }

    /**
     * 解析 yyyy-MM-dd 文本为日期。
     * 空文本按参数错误处理；日历上不存在的日期按解析失败处理。
     */
    public static LocalDate parseDate(String text) {
        return parseDate(text, ISO_PATTERN);
    }

    public static LocalDate parseDate(String text, String pattern) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("日期文本不能为空");
        }
        // 修复 BUG-001：默认 SMART 解析会把 2023-02-29 静默改成 2023-02-28，
        // 日期窗口统计会因此多算一天，改为 STRICT 并统一使用日历年 uuuu。
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern.replace("yyyy", "uuuu"))
                .withResolverStyle(ResolverStyle.STRICT);
        return LocalDate.parse(text.trim(), formatter);
    }

    /**
     * 按指定模板格式化日期。
     */
    public static String format(LocalDate date, String pattern) {
        if (date == null) {
            throw new IllegalArgumentException("日期不能为空");
        }
        return date.format(DateTimeFormatter.ofPattern(pattern));
    }

    /**
     * 计算两个日期之间的间隔天数（需求定义为绝对值）。
     */
    public static long daysBetween(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("日期不能为空");
        }
        // 修复 BUG-002：原实现直接返回有符号差值，倒序输入得到 -7，
        // 与 REQ-REC-006“间隔天数取绝对值”不符，改为 abs。
        return Math.abs(ChronoUnit.DAYS.between(from, to));
    }

    /**
     * 公历闰年判定。
     */
    public static boolean isLeapYear(int year) {
        return java.time.Year.isLeap(year);
    }

    /**
     * 近 N 天行为窗口的起始日期（含当天）。
     */
    public static LocalDate windowStart(LocalDate today, int days) {
        if (today == null) {
            throw new IllegalArgumentException("日期不能为空");
        }
        if (days < 1) {
            throw new IllegalArgumentException("窗口天数必须大于 0");
        }
        return today.minusDays(days);
    }
}
