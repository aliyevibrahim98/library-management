package org.example.librarymanagement.loan.dto;

import java.time.Instant;
import org.example.librarymanagement.loan.enums.LoanStatus;

public record LoanResponse(
        Long id,
        Long memberId,
        Long bookId,
        LoanStatus status,
        Instant borrowedAt,
        Instant returnedAt) {
}