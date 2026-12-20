package org.example.librarymanagement.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.auth.dto.AuthResponse;
import org.example.librarymanagement.auth.dto.LoginRequest;
import org.example.librarymanagement.auth.dto.RegisterRequest;
import org.example.librarymanagement.auth.dto.UserInfoResponse;
import org.example.librarymanagement.auth.security.AppUserDetails;
import org.example.librarymanagement.auth.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Qeydiyyat və giriş")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Qeydiyyat",
            description = "USER rolunda hesab və ona bağlı üzv (Member) yaradılır.")
    @ApiResponse(responseCode = "201", description = "Hesab yaradıldı")
    @ApiResponse(responseCode = "400", description = "Validasiya xətası")
    @ApiResponse(responseCode = "409", description = "DUPLICATE_EMAIL")
    public UserInfoResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    @Operation(summary = "Giriş", description = "Uğurlu olduqda JWT token qaytarır.")
    @ApiResponse(responseCode = "200", description = "Token")
    @ApiResponse(responseCode = "401", description = "INVALID_CREDENTIALS")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request.email(), request.password());
    }

    @GetMapping("/me")
    @Operation(summary = "Cari istifadəçi")
    @ApiResponse(responseCode = "200", description = "İstifadəçi məlumatı")
    @ApiResponse(responseCode = "401", description = "UNAUTHORIZED")
    public UserInfoResponse me(@AuthenticationPrincipal AppUserDetails user) {
        if (user == null) {
            throw new AccessDeniedException("Access denied");
        }
        return new UserInfoResponse(user.getId(), user.getEmail(), user.getRole(), user.getMemberId());
    }
}
