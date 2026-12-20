package org.example.librarymanagement.auth.enums;

import org.example.librarymanagement.common.exception.ErrorCode;

public enum AuthErrorCode implements ErrorCode {
    INVALID_CREDENTIALS,
    UNAUTHORIZED,
    ACCESS_DENIED
}
