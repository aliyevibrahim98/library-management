package org.example.librarymanagement.member.dto;

public record MemberResponse(
        Long id,
        String firstName,
        String lastName,
        String email) {
}