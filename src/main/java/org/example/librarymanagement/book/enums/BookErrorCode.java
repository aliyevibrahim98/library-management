package org.example.librarymanagement.book.enums;

import org.example.librarymanagement.common.exception.ErrorCode;

public enum BookErrorCode implements ErrorCode {
    DUPLICATE_ISBN,
    INVALID_TOTAL_COPIES,
    DELETE_BLOCKED_BY_HISTORY
}
