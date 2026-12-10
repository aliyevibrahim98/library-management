package org.example.librarymanagement.loan.mapper;

import org.example.librarymanagement.loan.dto.LoanResponse;
import org.example.librarymanagement.loan.entity.Loan;
import org.springframework.stereotype.Component;

@Component
public class LoanMapper {

    public LoanResponse toResponse(Loan loan) {
        return new LoanResponse(
                loan.getId(),
                loan.getMember().getId(),
                loan.getBook().getId(),
                loan.getStatus(),
                loan.getBorrowedAt(),
                loan.getReturnedAt());
    }
}