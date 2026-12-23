package com.realrec.mall.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 团队分工表单元测试：五个角色与姓名首字。
 */
class TeamRosterTest {

    @Test
    @DisplayName("R1 五名成员按 A-E 排列，姓名首字与缺省值正确")
    void membersAndInitials() {
        TeamRoster roster = new TeamRoster();
        assertEquals(5, roster.members().size());
        assertEquals("A", roster.members().get(0).code());
        assertEquals("陈威州", roster.members().get(0).name());
        assertEquals("陈", roster.members().get(0).getInitial());
        assertEquals("E", roster.members().get(4).code());
        assertEquals("曹亦轩", roster.members().get(4).name());
        assertTrue(roster.members().stream().allMatch(m -> m.href().startsWith("/team/")));

        TeamRoster.Member unnamed = new TeamRoster.Member("Z", " ", "角色", "职责",
                "技术", "演示", "实现", "/team/z", "#000000");
        assertEquals("Z", unnamed.getInitial());
    }
}
