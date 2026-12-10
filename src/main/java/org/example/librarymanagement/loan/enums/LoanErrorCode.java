package org.example.librarymanagement.loan.enums;

import org.example.librarymanagement.common.exception.ErrorCode;

public enum LoanErrorCode implements ErrorCode {
    LOAN_LIMIT_REACHED,
    ALREADY_BORROWED,
    NO_COPIES_AVAILABLE,
    LOAN_ALREADY_RETURNED
}
