package org.example.librarymanagement.web.controller;

import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.auth.security.AppUserDetails;
import org.example.librarymanagement.book.dto.BookResponse;
import org.example.librarymanagement.book.service.BookService;
import org.example.librarymanagement.common.exception.BusinessRuleException;
import org.example.librarymanagement.common.exception.DuplicateResourceException;
import org.example.librarymanagement.common.exception.ResourceNotFoundException;
import org.example.librarymanagement.loan.dto.CreateLoanRequest;
import org.example.librarymanagement.loan.dto.LoanResponse;
import org.example.librarymanagement.loan.enums.LoanStatus;
import org.example.librarymanagement.loan.service.LoanService;
import org.example.librarymanagement.web.support.WebErrors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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
public class BookWebController {

    private static final int PAGE_SIZE = 9;

    private final BookService bookService;
    private final LoanService loanService;
    private final WebErrors webErrors;

    @GetMapping("/books")
    public String books(@RequestParam(defaultValue = "0") int page,
                        @AuthenticationPrincipal AppUserDetails user, Model model) {
        Page<BookResponse> books = bookService.getAll(PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by("title")));
        Long memberId = user == null ? null : user.getMemberId();

        Set<Long> borrowedBookIds = Set.of();
        if (memberId != null) {
            borrowedBookIds = loanService.getAll(memberId, LoanStatus.ACTIVE, PageRequest.of(0, 100)).stream()
                    .map(LoanResponse::bookId)
                    .collect(Collectors.toSet());
        }
        model.addAttribute("page", books);
        model.addAttribute("canBorrow", memberId != null);
        model.addAttribute("borrowedBookIds", borrowedBookIds);
        return "books";
    }

    @PostMapping("/books/{id}/borrow")
    public String borrow(@PathVariable Long id, @RequestParam(defaultValue = "0") int page,
                         @AuthenticationPrincipal AppUserDetails user, RedirectAttributes redirectAttributes) {
        if (user == null || user.getMemberId() == null) {
            redirectAttributes.addFlashAttribute("error", "Yalnız üzv hesabı kitab götürə bilər");
            return "redirect:/books?page=" + page;
        }
        try {
            loanService.borrow(new CreateLoanRequest(user.getMemberId(), id));
            redirectAttributes.addFlashAttribute("success", "Kitab uğurla götürüldü");
        } catch (BusinessRuleException | DuplicateResourceException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("error", webErrors.message(ex));
        }
        return "redirect:/books?page=" + page;
    }
}
