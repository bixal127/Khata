package com.khata.web;

import com.khata.domain.Customer;
import com.khata.domain.Entry;
import com.khata.dto.CustomerForm;
import com.khata.dto.EntryForm;
import com.khata.dto.RecordedEntry;
import com.khata.exception.FutureDateException;
import com.khata.security.ShopUser;
import com.khata.service.CustomerService;
import com.khata.service.EntryService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Controller
@RequestMapping("/customers")
public class CustomerController {

    private final CustomerService customerService;
    private final EntryService entryService;
    private final Money money;

    public CustomerController(CustomerService customerService, EntryService entryService, Money money) {
        this.customerService = customerService;
        this.entryService = entryService;
        this.money = money;
    }

    @GetMapping
    public String list(@AuthenticationPrincipal ShopUser user, @RequestParam(defaultValue = "") String q,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("q", q);
        model.addAttribute("customers", customerService.search(user.getShopId(), q, page));
        return "customers/list";
    }

    @GetMapping("/new")
    public String addForm(@ModelAttribute("form") CustomerForm form) {
        return "customers/form";
    }

    @PostMapping
    public String add(@AuthenticationPrincipal ShopUser user, @Valid @ModelAttribute("form") CustomerForm form,
                      BindingResult result, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return "customers/form";
        }
        Customer customer = customerService.add(user.getShopId(), form);
        redirect.addFlashAttribute("success", "Customer added.");
        return "redirect:/customers/" + customer.getId();
    }

    @GetMapping("/{id}")
    public String view(@AuthenticationPrincipal ShopUser user, @PathVariable Long id, Model model) {
        Customer customer = customerService.get(user.getShopId(), id);
        model.addAttribute("form", new EntryForm(entryService.today()));
        return customerPage(customer, model);
    }

    @PostMapping("/{id}/entries")
    public String addEntry(@AuthenticationPrincipal ShopUser user, @PathVariable Long id,
                           @Valid @ModelAttribute("form") EntryForm form, BindingResult result,
                           Model model, RedirectAttributes redirect) {
        Customer customer = customerService.get(user.getShopId(), id);
        if (result.hasErrors()) {
            return customerPage(customer, model);
        }
        try {
            RecordedEntry recorded = entryService.record(user.getShopId(), id, form);
            Entry entry = recorded.entry();
            redirect.addFlashAttribute("success", (recorded.duplicate() ? "Already saved: " : "Saved: ")
                    + entry.getType().getLabel() + " " + money.format(entry.getAmount()));
            return "redirect:/customers/" + entry.getCustomerId();
        } catch (FutureDateException ex) {
            result.rejectValue("entryDate", "future", ex.getMessage());
            return customerPage(customer, model);
        }
    }

    /** Everything the customer page shows, except the form. */
    private String customerPage(Customer customer, Model model) {
        model.addAttribute("customer", customer);
        model.addAttribute("today", entryService.today());
        model.addAttribute("balance", entryService.balance(customer.getShopId(), customer.getId()));
        model.addAttribute("history", entryService.history(customer.getShopId(), customer.getId()));
        if (customer.getShareToken() != null) {
            model.addAttribute("shareUrl", ServletUriComponentsBuilder.fromCurrentContextPath()
                    .path("/k/{token}").buildAndExpand(customer.getShareToken()).toUriString());
        }
        return "customers/view";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@AuthenticationPrincipal ShopUser user, @PathVariable Long id, Model model) {
        Customer customer = customerService.get(user.getShopId(), id);
        model.addAttribute("customer", customer);
        model.addAttribute("form", new CustomerForm(customer));
        return "customers/form";
    }

    @PostMapping("/{id}")
    public String edit(@AuthenticationPrincipal ShopUser user, @PathVariable Long id,
                       @Valid @ModelAttribute("form") CustomerForm form, BindingResult result,
                       Model model, RedirectAttributes redirect) {
        // Loaded first, so another shop's customer is a 404 even when the form has mistakes
        model.addAttribute("customer", customerService.get(user.getShopId(), id));
        if (result.hasErrors()) {
            return "customers/form";
        }
        customerService.edit(user.getShopId(), id, form);
        redirect.addFlashAttribute("success", "Changes saved.");
        return "redirect:/customers/" + id;
    }
}
