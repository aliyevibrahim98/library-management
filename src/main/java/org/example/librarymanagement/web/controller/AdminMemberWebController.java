package org.example.librarymanagement.web.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.common.exception.BusinessRuleException;
import org.example.librarymanagement.common.exception.DuplicateResourceException;
import org.example.librarymanagement.common.exception.ResourceNotFoundException;
import org.example.librarymanagement.member.dto.UpdateMemberRequest;
import org.example.librarymanagement.member.service.MemberService;
import org.example.librarymanagement.web.form.MemberForm;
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
@RequestMapping("/admin/members")
@RequiredArgsConstructor
public class AdminMemberWebController {

    private static final int PAGE_SIZE = 10;

    private final MemberService memberService;
    private final WebErrors webErrors;

    @GetMapping
    public String list(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", memberService.getAll(
                PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by("lastName", "firstName"))));
        return "admin/members";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        try {
            model.addAttribute("form", MemberForm.from(memberService.getById(id)));
        } catch (ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("error", webErrors.message(ex));
            return "redirect:/admin/members";
        }
        model.addAttribute("action", "/admin/members/" + id);
        return "admin/member-form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") MemberForm form,
                         BindingResult bindingResult, Model model, RedirectAttributes redirectAttributes) {
        if (!bindingResult.hasErrors()) {
            try {
                memberService.update(id, new UpdateMemberRequest(form.getFirstName(),
                        form.getLastName(), form.getEmail()));
                redirectAttributes.addFlashAttribute("success", "Üzv yeniləndi");
                return "redirect:/admin/members";
            } catch (DuplicateResourceException ex) {
                bindingResult.rejectValue("email", "duplicate", webErrors.message(ex));
            } catch (ResourceNotFoundException ex) {
                redirectAttributes.addFlashAttribute("error", webErrors.message(ex));
                return "redirect:/admin/members";
            }
        }
        model.addAttribute("action", "/admin/members/" + id);
        return "admin/member-form";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            memberService.delete(id);
            redirectAttributes.addFlashAttribute("success", "Üzv silindi");
        } catch (BusinessRuleException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("error", webErrors.message(ex));
        }
        return "redirect:/admin/members";
    }
}
