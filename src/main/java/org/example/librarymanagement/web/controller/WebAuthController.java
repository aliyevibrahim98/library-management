package org.example.librarymanagement.web.controller;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.auth.config.SecurityConfig;
import org.example.librarymanagement.auth.dto.AuthResponse;
import org.example.librarymanagement.auth.dto.RegisterRequest;
import org.example.librarymanagement.auth.jwt.JwtService;
import org.example.librarymanagement.auth.service.AuthService;
import org.example.librarymanagement.common.exception.DuplicateResourceException;
import org.example.librarymanagement.web.form.RegisterForm;
import org.example.librarymanagement.web.support.WebErrors;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class WebAuthController {

    private final AuthService authService;
    private final JwtService jwtService;
    private final WebErrors webErrors;

    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam String email, @RequestParam String password,
                        HttpServletResponse response, RedirectAttributes redirectAttributes) {
        try {
            AuthResponse auth = authService.login(email, password);
            addTokenCookie(response, auth.token());
            return "redirect:/";
        } catch (AuthenticationException ex) {
            redirectAttributes.addFlashAttribute("error", "E-poçt və ya parol yanlışdır");
            return "redirect:/login";
        }
    }

    @GetMapping("/register")
    public String registerPage(Model model) {
        model.addAttribute("form", new RegisterForm());
        return "register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegisterForm form, BindingResult bindingResult,
                           HttpServletResponse response) {
        if (bindingResult.hasErrors()) {
            return "register";
        }
        try {
            authService.register(new RegisterRequest(form.getFirstName(), form.getLastName(),
                    form.getEmail(), form.getPassword()));
        } catch (DuplicateResourceException ex) {
            bindingResult.rejectValue("email", "duplicate", webErrors.message(ex));
            return "register";
        }
        AuthResponse auth = authService.login(form.getEmail(), form.getPassword());
        addTokenCookie(response, auth.token());
        return "redirect:/books";
    }

    private void addTokenCookie(HttpServletResponse response, String token) {
        ResponseCookie cookie = ResponseCookie.from(SecurityConfig.JWT_COOKIE, token)
                .httpOnly(true)
                .secure(false) // HTTPS arxasında true edin
                .sameSite("Strict")
                .path("/")
                .maxAge(jwtService.getTtl())
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
