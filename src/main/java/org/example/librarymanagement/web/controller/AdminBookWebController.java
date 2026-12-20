package org.example.librarymanagement.web.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.book.dto.BookResponse;
import org.example.librarymanagement.book.dto.CreateBookRequest;
import org.example.librarymanagement.book.dto.UpdateBookRequest;
import org.example.librarymanagement.book.service.BookService;
import org.example.librarymanagement.common.exception.BusinessRuleException;
import org.example.librarymanagement.common.exception.DuplicateResourceException;
import org.example.librarymanagement.common.exception.ResourceNotFoundException;
import org.example.librarymanagement.web.form.BookForm;
import org.example.librarymanagement.web.support.WebErrors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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

@Controller
@RequestMapping("/admin/books")
@RequiredArgsConstructor
public class AdminBookWebController {

    private static final int PAGE_SIZE = 10;

    private final BookService bookService;
    private final WebErrors webErrors;

    @GetMapping
    public String list(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", bookService.getAll(
                PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by("title"))));
        return "admin/books";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new BookForm());
        model.addAttribute("action", "/admin/books");
        model.addAttribute("heading", "Yeni kitab");
        return "admin/book-form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") BookForm form, BindingResult bindingResult,
                         Model model, RedirectAttributes redirectAttributes) {
        if (!bindingResult.hasErrors()) {
            try {
                bookService.create(new CreateBookRequest(form.getIsbn(), form.getTitle(),
                        form.getAuthor(), form.getTotalCopies()));
                redirectAttributes.addFlashAttribute("success", "Kitab yaradıldı");
                return "redirect:/admin/books";
            } catch (DuplicateResourceException ex) {
                bindingResult.rejectValue("isbn", "duplicate", webErrors.message(ex));
            }
        }
        model.addAttribute("action", "/admin/books");
        model.addAttribute("heading", "Yeni kitab");
        return "admin/book-form";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        try {
            BookResponse book = bookService.getById(id);
            model.addAttribute("form", BookForm.from(book));
        } catch (ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("error", webErrors.message(ex));
            return "redirect:/admin/books";
        }
        model.addAttribute("action", "/admin/books/" + id);
        model.addAttribute("heading", "Kitabı redaktə et");
        return "admin/book-form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") BookForm form,
                         BindingResult bindingResult, Model model, RedirectAttributes redirectAttributes) {
        if (!bindingResult.hasErrors()) {
            try {
                bookService.update(id, new UpdateBookRequest(form.getIsbn(), form.getTitle(),
                        form.getAuthor(), form.getTotalCopies()));
                redirectAttributes.addFlashAttribute("success", "Kitab yeniləndi");
                return "redirect:/admin/books";
            } catch (DuplicateResourceException ex) {
                bindingResult.rejectValue("isbn", "duplicate", webErrors.message(ex));
            } catch (BusinessRuleException ex) {
                bindingResult.rejectValue("totalCopies", "invalid", webErrors.message(ex));
            } catch (ResourceNotFoundException ex) {
                redirectAttributes.addFlashAttribute("error", webErrors.message(ex));
                return "redirect:/admin/books";
            }
        }
        model.addAttribute("action", "/admin/books/" + id);
        model.addAttribute("heading", "Kitabı redaktə et");
        return "admin/book-form";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            bookService.delete(id);
            redirectAttributes.addFlashAttribute("success", "Kitab silindi");
        } catch (BusinessRuleException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("error", webErrors.message(ex));
        }
        return "redirect:/admin/books";
    }
}
