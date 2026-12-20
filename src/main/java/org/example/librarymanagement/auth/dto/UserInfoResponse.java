package org.example.librarymanagement.auth.dto;

import org.example.librarymanagement.user.enums.Role;

public record UserInfoResponse(
        Long id,
        String email,
        Role role,
        Long memberId) {
}
