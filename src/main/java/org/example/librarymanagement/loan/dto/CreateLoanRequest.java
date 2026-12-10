package org.example.librarymanagement.loan.dto;

import jakarta.validation.constraints.NotNull;

public record CreateLoanRequest(
        @NotNull(message = "{loan.memberId.required}")
        Long memberId,

        @NotNull(message = "{loan.bookId.required}")
        Long bookId) {
}