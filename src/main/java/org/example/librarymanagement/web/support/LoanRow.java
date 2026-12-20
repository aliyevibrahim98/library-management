package org.example.librarymanagement.web.support;

import org.example.librarymanagement.loan.enums.LoanStatus;

public record LoanRow(
        Long id,
        Long memberId,
        String memberName,
        Long bookId,
        String bookTitle,
        LoanStatus status,
        String borrowedAt,
        String returnedAt) {

    public boolean isActive() {
        return status == LoanStatus.ACTIVE;
    }
}
