package org.example.librarymanagement.web.controller;

import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.auth.security.AccessPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class HomeController {

    private final AccessPolicy accessPolicy;

    @GetMapping("/")
    public String home(Authentication authentication) {
        return accessPolicy.isAdmin(authentication) ? "redirect:/admin/loans" : "redirect:/books";
    }
}
