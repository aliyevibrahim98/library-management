package org.example.librarymanagement.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ResourceType {
    BOOK("Book"),
    MEMBER("Member"),
    LOAN("Loan");

    private final String displayName;
}
