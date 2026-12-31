package com.khata.web;

import com.khata.domain.Entry;
import com.khata.exception.CannotReverseException;
import com.khata.security.ShopUser;
import com.khata.service.EntryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class EntryController {

    private final EntryService entryService;
    private final Money money;

    public EntryController(EntryService entryService, Money money) {
        this.entryService = entryService;
        this.money = money;
    }

    @PostMapping("/entries/{id}/reverse")
    public String reverse(@AuthenticationPrincipal ShopUser user, @PathVariable Long id, RedirectAttributes redirect) {
        Entry entry = entryService.get(user.getShopId(), id);
        try {
            entryService.reverse(user.getShopId(), id);
            redirect.addFlashAttribute("success",
                    "Reversed: " + entry.getType().getLabel() + " " + money.format(entry.getAmount()));
        } catch (CannotReverseException ex) {
            redirect.addFlashAttribute("problem", ex.getMessage());
        }
        return "redirect:/customers/" + entry.getCustomerId();
    }
}
