package com.khata.web;

import com.khata.dto.SignupForm;
import com.khata.exception.EmailTakenException;
import com.khata.security.ShopUser;
import com.khata.service.ShopService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** POST /login and POST /logout are not here: Spring Security handles them. */
@Controller
public class AuthController {

    private final ShopService shopService;

    public AuthController(ShopService shopService) {
        this.shopService = shopService;
    }

    @GetMapping("/login")
    public String login(@AuthenticationPrincipal ShopUser user) {
        return user == null ? "auth/login" : "redirect:/dashboard";
    }

    @GetMapping("/signup")
    public String signupForm(@AuthenticationPrincipal ShopUser user, @ModelAttribute("form") SignupForm form) {
        return user == null ? "auth/signup" : "redirect:/dashboard";
    }

    @PostMapping("/signup")
    public String signUp(@Valid @ModelAttribute("form") SignupForm form, BindingResult result,
                         RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return "auth/signup";
        }
        try {
            shopService.signUp(form);
        } catch (EmailTakenException ex) {
            result.rejectValue("email", "taken", ex.getMessage());
            return "auth/signup";
        }
        redirect.addFlashAttribute("success", "Your shop account is ready. Log in to start.");
        return "redirect:/login";
    }
}
