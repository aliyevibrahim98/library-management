package org.example.librarymanagement.common.exception;

import lombok.Getter;

@Getter
public class DuplicateResourceException extends RuntimeException {

    private final ErrorCode code;
    private final Object[] args;

    public DuplicateResourceException(ErrorCode code, Object... args) {
        super(code.name());
        this.code = code;
        this.args = args;
    }
}
