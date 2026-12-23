package com.realrec.mall.service;

import com.realrec.mall.domain.User;
import com.realrec.mall.repo.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用户服务单元测试：注册校验、登录、当前用户回退与查询。
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    private User demo() {
        return new User("demo", "HASH", "演示用户", "#315C6B", "bio", LocalDateTime.now());
    }

    @Test
    @DisplayName("U1 注册校验：用户名、密码、重复用户名与昵称长度")
    void registerRejectsInvalidInput() {
        IllegalArgumentException e1 = assertThrows(IllegalArgumentException.class,
                () -> userService.register("ab", "secret1", "ok"));
        assertEquals("用户名需为 3-16 位小写字母、数字或下划线", e1.getMessage());

        IllegalArgumentException e2 = assertThrows(IllegalArgumentException.class,
                () -> userService.register("Bad Name", "secret1", "ok"));
        assertEquals("用户名需为 3-16 位小写字母、数字或下划线", e2.getMessage());

        IllegalArgumentException e3 = assertThrows(IllegalArgumentException.class,
                () -> userService.register("tester", "12345", "ok"));
        assertEquals("密码至少 6 位", e3.getMessage());

        when(userRepository.existsByUsername("taken")).thenReturn(true);
        IllegalArgumentException e4 = assertThrows(IllegalArgumentException.class,
                () -> userService.register("taken", "secret1", "ok"));
        assertEquals("这个用户名已经被注册", e4.getMessage());

        when(userRepository.existsByUsername("fresh")).thenReturn(false);
        IllegalArgumentException e5 = assertThrows(IllegalArgumentException.class,
                () -> userService.register("fresh", "secret1", "一二三四五六七八九十一二三四五六七"));
        assertEquals("昵称最多 16 个字", e5.getMessage());
    }

    @Test
    @DisplayName("U2 注册成功：用户名小写、昵称默认值、密码加密")
    void registerNormalizesAndEncodes() {
        when(userRepository.existsByUsername("newuser")).thenReturn(false);
        when(passwordEncoder.encode("secret1")).thenReturn("ENC");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User saved = userService.register("NewUser", "secret1", "   ");

        assertEquals("newuser", saved.getUsername());
        assertEquals("ENC", saved.getPasswordHash());
        assertEquals("新朋友", saved.getNickname());
        assertNotNull(saved.getAvatarColor());
        assertTrue(saved.getAvatarColor().startsWith("#"));
        assertEquals("刚刚加入 RealRec，正在建立自己的口味。", saved.getBio());
    }

    @Test
    @DisplayName("U3 登录：空参数、用户不存在、密码错误与成功")
    void loginBranches() {
        assertNull(userService.login(null, "secret1"));
        assertNull(userService.login("demo", null));

        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());
        assertNull(userService.login("ghost", "secret1"));

        User demo = demo();
        when(userRepository.findByUsername("demo")).thenReturn(Optional.of(demo));
        when(passwordEncoder.matches("wrong", "HASH")).thenReturn(false);
        assertNull(userService.login(" DEMO ", "wrong"));

        when(passwordEncoder.matches("demo123", "HASH")).thenReturn(true);
        assertSame(demo, userService.login("DEMO", "demo123"));
    }

    @Test
    @DisplayName("U4 当前用户：会话命中、会话失效回退演示用户、游客回退演示用户")
    void currentUserFallbacks() {
        User demo = demo();
        User other = new User("lin", "HASH", "小林", "#8A5A3B", "bio", LocalDateTime.now());

        MockHttpSession session = new MockHttpSession();
        session.setAttribute(UserService.SESSION_UID, 7L);
        when(userRepository.findById(7L)).thenReturn(Optional.of(other));
        assertSame(other, userService.currentUser(session));
        assertTrue(userService.isLoggedIn(session));

        MockHttpSession stale = new MockHttpSession();
        stale.setAttribute(UserService.SESSION_UID, 8L);
        when(userRepository.findById(8L)).thenReturn(Optional.empty());
        when(userRepository.findByUsername("demo")).thenReturn(Optional.of(demo));
        assertSame(demo, userService.currentUser(stale));

        MockHttpSession guest = new MockHttpSession();
        when(userRepository.findByUsername("demo")).thenReturn(Optional.of(demo));
        assertSame(demo, userService.currentUser(guest));
        assertFalse(userService.isLoggedIn(guest));
    }

    @Test
    @DisplayName("U5 查询与统计：按 id、用户名、演示用户、数量与全量列表")
    void findersAndCounts() {
        User demo = demo();
        when(userRepository.findById(1L)).thenReturn(Optional.of(demo));
        when(userRepository.findById(2L)).thenReturn(Optional.empty());
        when(userRepository.findByUsername("demo")).thenReturn(Optional.of(demo));
        when(userRepository.findByUsername("none")).thenReturn(Optional.empty());
        when(userRepository.count()).thenReturn(40L);
        when(userRepository.findAll()).thenReturn(List.of(demo));

        assertSame(demo, userService.findById(1L));
        assertNull(userService.findById(2L));
        assertSame(demo, userService.findByUsername("demo"));
        assertNull(userService.findByUsername("none"));
        assertSame(demo, userService.demoUser());
        assertEquals(40L, userService.userCount());
        assertEquals(1, userService.allUsers().size());
        verify(userRepository, org.mockito.Mockito.times(2)).findByUsername("demo");
    }
}
