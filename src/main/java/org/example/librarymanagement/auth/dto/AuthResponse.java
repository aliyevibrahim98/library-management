package org.example.librarymanagement.auth.dto;

import org.example.librarymanagement.user.enums.Role;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInSeconds,
        String email,
        Role role,
        Long memberId) {
}
