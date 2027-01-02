package com.realrec.mall.web;

import com.realrec.mall.domain.User;
import com.realrec.mall.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;

@Controller
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) String next,
                            HttpSession session, Model model,
                            HttpServletResponse response) throws IOException {
        if (userService.isLoggedIn(session)) {
            redirect(response, "/");
            return null;
        }
        model.addAttribute("next", safeNext(next));
        model.addAttribute("active", "login");
        return "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam String username,
                        @RequestParam String password,
                        @RequestParam(required = false) String next,
                        HttpSession session, Model model,
                        HttpServletResponse response) throws IOException {
        User user = userService.login(username, password);
        if (user == null) {
            model.addAttribute("error", "账号或密码不正确，试试演示账号 demo / demo123");
            model.addAttribute("username", username);
            model.addAttribute("next", safeNext(next));
            model.addAttribute("active", "login");
            return "login";
        }
        session.setAttribute(UserService.SESSION_UID, user.getId());
        redirect(response, safeNext(next));
        return null;
    }

    @GetMapping("/register")
    public String registerPage(HttpSession session, Model model,
                               HttpServletResponse response) throws IOException {
        if (userService.isLoggedIn(session)) {
            redirect(response, "/");
            return null;
        }
        model.addAttribute("active", "login");
        return "register";
    }

    @PostMapping("/register")
    public String register(@RequestParam String username,
                           @RequestParam String password,
                           @RequestParam(required = false) String nickname,
                           HttpSession session, Model model,
                           HttpServletResponse response) throws IOException {
        try {
            User user = userService.register(username, password, nickname);
            session.setAttribute(UserService.SESSION_UID, user.getId());
            redirect(response, "/");
            return null;
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("username", username);
            model.addAttribute("nickname", nickname);
            model.addAttribute("active", "login");
            return "register";
        }
    }

    @PostMapping("/logout")
    public String logout(HttpSession session, HttpServletResponse response) throws IOException {
        session.invalidate();
        redirect(response, "/");
        return null;
    }

    @GetMapping("/logout")
    public String logoutGet(HttpSession session, HttpServletResponse response) throws IOException {
        session.invalidate();
        redirect(response, "/");
        return null;
    }

    private void redirect(HttpServletResponse response, String path) {
        response.setStatus(HttpServletResponse.SC_FOUND);
        response.setHeader("Location", path);
    }

    private String safeNext(String next) {
        if (next == null || next.isBlank()) {
            return "/";
        }
        if (!next.startsWith("/") || next.startsWith("//")) {
            return "/";
        }
        if (next.indexOf('\\') >= 0 || next.chars().anyMatch(c -> c < 0x20 || c == 0x7f)) {
            return "/";
        }
        return next;
    }
}
