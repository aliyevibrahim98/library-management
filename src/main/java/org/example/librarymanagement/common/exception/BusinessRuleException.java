package org.example.librarymanagement.common.exception;

import lombok.Getter;

@Getter
public class BusinessRuleException extends RuntimeException {

    private final ErrorCode code;
    private final Object[] args;

    public BusinessRuleException(ErrorCode code, Object... args) {
        super(code.name());
        this.code = code;
        this.args = args;
    }
}
