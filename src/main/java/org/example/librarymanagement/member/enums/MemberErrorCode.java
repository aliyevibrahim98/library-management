package org.example.librarymanagement.member.enums;

import org.example.librarymanagement.common.exception.ErrorCode;

public enum MemberErrorCode implements ErrorCode {
    DUPLICATE_EMAIL,
    DELETE_BLOCKED_BY_HISTORY
}
