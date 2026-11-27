package com.realrec.mall.web;

import com.realrec.mall.domain.User;
import com.realrec.mall.service.BehaviorService;
import com.realrec.mall.service.ProductService;
import com.realrec.mall.service.TeamRoster;
import com.realrec.mall.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.time.LocalDate;

@ControllerAdvice
public class GlobalModelAdvice {

    private final UserService userService;
    private final ProductService productService;
    private final BehaviorService behaviorService;
    private final TeamRoster teamRoster;

    public GlobalModelAdvice(UserService userService, ProductService productService,
                             BehaviorService behaviorService, TeamRoster teamRoster) {
        this.userService = userService;
        this.productService = productService;
        this.behaviorService = behaviorService;
        this.teamRoster = teamRoster;
    }

    @ModelAttribute
    public void addGlobals(HttpServletRequest request, HttpSession session, Model model) {
        if (request.getRequestURI().startsWith("/api/") || request.getRequestURI().startsWith("/h2-console")) {
            return;
        }
        User me = userService.currentUser(session);
        boolean guest = !userService.isLoggedIn(session);
        model.addAttribute("me", me);
        model.addAttribute("guest", guest);
        model.addAttribute("categories", productService.categories());
        model.addAttribute("favoriteIds", me == null ? java.util.Set.of() : behaviorService.favoriteIds(me.getId()));
        model.addAttribute("favoriteCount", me == null ? 0 : behaviorService.favoriteProducts(me.getId()).size());
        model.addAttribute("teamMembers", teamRoster.members());
        model.addAttribute("today", LocalDate.now());
    }
}
