package org.example.librarymanagement.member.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateMemberRequest(
        @NotBlank(message = "{member.firstName.required}")
        @Size(max = 100, message = "{member.firstName.size}")
        String firstName,

        @NotBlank(message = "{member.lastName.required}")
        @Size(max = 100, message = "{member.lastName.size}")
        String lastName,

        @NotBlank(message = "{member.email.required}")
        @Email(message = "{member.email.invalid}")
        @Size(max = 255, message = "{member.email.size}")
        String email) {
}