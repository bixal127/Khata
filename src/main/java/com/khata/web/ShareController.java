package com.khata.web;

import com.khata.security.ShopUser;
import com.khata.service.ShareService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ShareController {

    private final ShareService shareService;

    public ShareController(ShareService shareService) {
        this.shareService = shareService;
    }

    @PostMapping("/customers/{id}/share")
    public String turnOn(@AuthenticationPrincipal ShopUser user, @PathVariable Long id, RedirectAttributes redirect) {
        shareService.turnOn(user.getShopId(), id);
        redirect.addFlashAttribute("success", "The new link is ready. Any older link has stopped working.");
        redirect.addFlashAttribute("shareOpen", true);
        return "redirect:/customers/" + id;
    }

    @PostMapping("/customers/{id}/share/off")
    public String turnOff(@AuthenticationPrincipal ShopUser user, @PathVariable Long id, RedirectAttributes redirect) {
        shareService.turnOff(user.getShopId(), id);
        redirect.addFlashAttribute("success", "The link is off. It no longer opens.");
        return "redirect:/customers/" + id;
    }

    /**
     * Public: SecurityConfig lets /k/* through without a login. The pattern allows only the characters
     * a token can have, so any other text is a 404 at once and never reaches the database.
     */
    @GetMapping("/k/{token:[A-Za-z0-9_-]+}")
    public String open(@PathVariable String token, Model model, HttpServletResponse response) {
        response.setHeader("X-Robots-Tag", "noindex"); // search engines must not list it
        response.setHeader("Referrer-Policy", "no-referrer"); // the secret address is not sent to other sites
        model.addAttribute("khata", shareService.open(token));
        return "shared";
    }
}
