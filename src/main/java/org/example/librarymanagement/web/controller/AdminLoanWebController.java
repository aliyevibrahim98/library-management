package org.example.librarymanagement.web.controller;

import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.book.service.BookService;
import org.example.librarymanagement.common.exception.BusinessRuleException;
import org.example.librarymanagement.common.exception.DuplicateResourceException;
import org.example.librarymanagement.common.exception.ResourceNotFoundException;
import org.example.librarymanagement.loan.dto.CreateLoanRequest;
import org.example.librarymanagement.loan.enums.LoanStatus;
import org.example.librarymanagement.loan.service.LoanService;
import org.example.librarymanagement.member.service.MemberService;
import org.example.librarymanagement.web.support.LoanViewService;
import org.example.librarymanagement.web.support.WebErrors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/loans")
@RequiredArgsConstructor
public class AdminLoanWebController {

    private static final int PAGE_SIZE = 10;

    private final LoanViewService loanViewService;
    private final LoanService loanService;
    private final MemberService memberService;
    private final BookService bookService;
    private final WebErrors webErrors;

    @GetMapping
    public String list(@RequestParam(defaultValue = "0") int page,
                       @RequestParam(required = false) LoanStatus status, Model model) {
        model.addAttribute("page", loanViewService.list(null, status,
                PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id"))));
        model.addAttribute("status", status);
        model.addAttribute("members", memberService.getAll(
                PageRequest.of(0, 100, Sort.by("lastName", "firstName"))).getContent());
        model.addAttribute("books", bookService.getAll(
                PageRequest.of(0, 100, Sort.by("title"))).getContent());
        return "admin/loans";
    }

    @PostMapping
    public String borrow(@RequestParam Long memberId, @RequestParam Long bookId,
                         RedirectAttributes redirectAttributes) {
        try {
            loanService.borrow(new CreateLoanRequest(memberId, bookId));
            redirectAttributes.addFlashAttribute("success", "İcarə yaradıldı");
        } catch (BusinessRuleException | DuplicateResourceException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("error", webErrors.message(ex));
        }
        return "redirect:/admin/loans";
    }

    @PostMapping("/{id}/return")
    public String returnLoan(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            loanService.returnLoan(id);
            redirectAttributes.addFlashAttribute("success", "Kitab qaytarıldı");
        } catch (BusinessRuleException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("error", webErrors.message(ex));
        }
        return "redirect:/admin/loans";
    }
}
