package com.khata.web;

import com.khata.dto.Statement;
import com.khata.exception.StatementDatesException;
import com.khata.security.ShopUser;
import com.khata.service.StatementService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
public class StatementController {

    private final StatementService statementService;
    private final StatementPdf statementPdf;

    public StatementController(StatementService statementService, StatementPdf statementPdf) {
        this.statementService = statementService;
        this.statementPdf = statementPdf;
    }

    /** Returns the PDF, or goes back to the customer with a message when the dates make no sense. */
    @GetMapping("/customers/{id}/statement.pdf")
    public Object statement(@AuthenticationPrincipal ShopUser user, @PathVariable Long id,
                            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                            RedirectAttributes redirect) {
        Statement statement;
        try {
            statement = statementService.create(user.getShopId(), id, from, to);
        } catch (StatementDatesException ex) {
            redirect.addFlashAttribute("problem", ex.getMessage());
            return "redirect:/customers/" + id;
        }
        String fileName = "statement-" + from + "-to-" + to + ".pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(fileName).build().toString())
                .body(statementPdf.draw(user.getShopName(), statement));
    }
}
