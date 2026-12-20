package org.example.librarymanagement.web.controller;

import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.auth.security.AccessPolicy;
import org.example.librarymanagement.auth.security.AppUserDetails;
import org.example.librarymanagement.common.exception.BusinessRuleException;
import org.example.librarymanagement.common.exception.ResourceNotFoundException;
import org.example.librarymanagement.loan.service.LoanService;
import org.example.librarymanagement.web.support.LoanRow;
import org.example.librarymanagement.web.support.LoanViewService;
import org.example.librarymanagement.web.support.WebErrors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class MyLoansWebController {

    private static final int PAGE_SIZE = 10;

    private final LoanViewService loanViewService;
    private final LoanService loanService;
    private final AccessPolicy accessPolicy;
    private final WebErrors webErrors;

    @GetMapping("/my-loans")
    public String myLoans(@RequestParam(defaultValue = "0") int page,
                          @AuthenticationPrincipal AppUserDetails user, Model model) {
        if (user == null || user.getMemberId() == null) {
            return "redirect:/admin/loans";
        }
        Page<LoanRow> loans = loanViewService.list(user.getMemberId(), null,
                PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id")));
        model.addAttribute("page", loans);
        return "my-loans";
    }

    @PostMapping("/my-loans/{id}/return")
    public String returnLoan(@PathVariable Long id, Authentication authentication,
                             RedirectAttributes redirectAttributes) {
        if (!accessPolicy.canAccessLoan(authentication, id)) {
            redirectAttributes.addFlashAttribute("error", "Bu icarə sizə aid deyil");
            return "redirect:/my-loans";
        }
        try {
            loanService.returnLoan(id);
            redirectAttributes.addFlashAttribute("success", "Kitab qaytarıldı");
        } catch (BusinessRuleException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("error", webErrors.message(ex));
        }
        return "redirect:/my-loans";
    }
}
