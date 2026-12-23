package com.realrec.mall.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 日期工具类测试：第一轮按 8 组设计入参覆盖正常、边界、非法三类。
 * 用例编号与《题3 日期工具类单元测试与覆盖率门禁实测》8 组入参表一一对应。
 */
class DateUtilsTest {

    @Test
    @DisplayName("G1 正常值：闰年 2 月 29 日可以解析")
    void g1_parseLeapDay() {
        assertEquals(LocalDate.of(2024, 2, 29), DateUtils.parseDate("2024-02-29"));
    }

    @Test
    @DisplayName("G2 边界值：非闰年 2 月 29 日必须解析失败")
    void g2_parseInvalidLeapDay() {
        assertThrows(DateTimeParseException.class, () -> DateUtils.parseDate("2023-02-29"));
    }

    @Test
    @DisplayName("G3 非法值：月份 13 必须解析失败")
    void g3_parseInvalidMonth() {
        assertThrows(DateTimeParseException.class, () -> DateUtils.parseDate("2024-13-01"));
    }

    @Test
    @DisplayName("G4 非法值：斜杠格式必须解析失败")
    void g4_parseWrongPattern() {
        assertThrows(DateTimeParseException.class, () -> DateUtils.parseDate("2024/03/15"));
    }

    @Test
    @DisplayName("G5 非法值：空输入必须抛参数异常")
    void g5_parseBlank() {
        assertThrows(IllegalArgumentException.class, () -> DateUtils.parseDate("  "));
    }

    @Test
    @DisplayName("G6 正常值：年末日期格式化")
    void g6_formatYearEnd() {
        assertEquals("2024-12-31", DateUtils.format(LocalDate.of(2024, 12, 31), DateUtils.ISO_PATTERN));
    }

    @Test
    @DisplayName("G7 边界值：跨年日期相差 1 天")
    void g7_daysBetweenAcrossYear() {
        assertEquals(1, DateUtils.daysBetween(LocalDate.of(2023, 12, 31), LocalDate.of(2024, 1, 1)));
    }

    @Test
    @DisplayName("G8 边界值：月末到闰日相差 29 天")
    void g8_daysBetweenMonthEnd() {
        assertEquals(29, DateUtils.daysBetween(LocalDate.of(2024, 1, 31), LocalDate.of(2024, 2, 29)));
    }

    @Test
    @DisplayName("G9 边界值：倒序输入的时间窗口间隔取绝对值")
    void g9_daysBetweenReversed() {
        assertEquals(7, DateUtils.daysBetween(LocalDate.of(2024, 3, 1), LocalDate.of(2024, 2, 23)));
    }

    @Test
    @DisplayName("G10 边界值：1900 年不是闰年（整百年不能被 400 整除）")
    void g10_leapYear1900() {
        assertEquals(false, DateUtils.isLeapYear(1900));
    }

    @Test
    @DisplayName("G11 边界值：2000 年是闰年（整百年能被 400 整除）")
    void g11_leapYear2000() {
        assertEquals(true, DateUtils.isLeapYear(2000));
    }

    @Test
    @DisplayName("G12 边界值：跨月窗口起点计算")
    void g12_windowStartAcrossMonth() {
        assertEquals(LocalDate.of(2024, 2, 23), DateUtils.windowStart(LocalDate.of(2024, 3, 1), 7));
    }

    @Test
    @DisplayName("G13 非法值：窗口天数 0 必须抛参数异常")
    void g13_windowStartZeroDays() {
        assertThrows(IllegalArgumentException.class,
                () -> DateUtils.windowStart(LocalDate.of(2024, 3, 1), 0));
    }

    @Test
    @DisplayName("G14 非法值：空日期对象格式化必须抛参数异常")
    void g14_formatNull() {
        assertThrows(IllegalArgumentException.class, () -> DateUtils.format(null, DateUtils.ISO_PATTERN));
    }

    @Test
    @DisplayName("G15 正常值：自定义模板 dd/MM/uuuu 解析")
    void g15_parseCustomPattern() {
        assertEquals(LocalDate.of(2024, 12, 31), DateUtils.parseDate("31/12/2024", "dd/MM/yyyy"));
    }
}
