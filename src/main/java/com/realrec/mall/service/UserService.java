package com.realrec.mall.service;

import com.realrec.mall.domain.User;
import com.realrec.mall.repo.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class UserService {

    public static final String SESSION_UID = "REALREC_UID";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public User findById(Long id) {
        return userRepository.findById(id).orElse(null);
    }

    @Transactional(readOnly = true)
    public User findByUsername(String username) {
        return userRepository.findByUsername(username).orElse(null);
    }

    @Transactional(readOnly = true)
    public User demoUser() {
        return userRepository.findByUsername("demo").orElse(null);
    }

    @Transactional(readOnly = true)
    public User currentUser(HttpSession session) {
        Object uid = session.getAttribute(SESSION_UID);
        if (uid instanceof Long id) {
            User user = userRepository.findById(id).orElse(null);
            if (user != null) {
                return user;
            }
        }
        return demoUser();
    }

    public boolean isLoggedIn(HttpSession session) {
        return session.getAttribute(SESSION_UID) != null;
    }

    @Transactional
    public User register(String username, String rawPassword, String nickname) {
        String name = username == null ? "" : username.trim().toLowerCase();
        if (!name.matches("[a-z0-9_]{3,16}")) {
            throw new IllegalArgumentException("用户名需为 3-16 位小写字母、数字或下划线");
        }
        if (rawPassword == null || rawPassword.length() < 6) {
            throw new IllegalArgumentException("密码至少 6 位");
        }
        if (userRepository.existsByUsername(name)) {
            throw new IllegalArgumentException("这个用户名已经被注册");
        }
        String nick = nickname == null || nickname.isBlank() ? "新朋友" : nickname.trim();
        if (nick.length() > 16) {
            throw new IllegalArgumentException("昵称最多 16 个字");
        }
        String[] colors = {"#E23D28", "#315C6B", "#6E7B52", "#8A5A3B", "#7A5B6E", "#42506B"};
        String color = colors[Math.abs(name.hashCode()) % colors.length];
        User user = new User(name, passwordEncoder.encode(rawPassword), nick, color,
                "刚刚加入 RealRec，正在建立自己的口味。", LocalDateTime.now());
        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public User login(String username, String rawPassword) {
        if (username == null || rawPassword == null) {
            return null;
        }
        User user = userRepository.findByUsername(username.trim().toLowerCase()).orElse(null);
        if (user == null || !passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            return null;
        }
        return user;
    }

    @Transactional(readOnly = true)
    public long userCount() {
        return userRepository.count();
    }

    @Transactional(readOnly = true)
    public List<User> allUsers() {
        return userRepository.findAll();
    }
}
