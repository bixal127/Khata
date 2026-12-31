package com.khata.web;

import com.khata.security.ShopUser;
import com.khata.service.DashboardService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final DashboardService dashboardService;

    public HomeController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/")
    public String landing(@AuthenticationPrincipal ShopUser user) {
        return user == null ? "landing" : "redirect:/dashboard";
    }

    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal ShopUser user, Model model) {
        model.addAttribute("dashboard", dashboardService.load(user.getShopId()));
        return "dashboard";
    }
}
