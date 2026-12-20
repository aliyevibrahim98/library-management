package org.example.librarymanagement.web.support;

import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.common.exception.BusinessRuleException;
import org.example.librarymanagement.common.exception.CommonErrorCode;
import org.example.librarymanagement.common.exception.DuplicateResourceException;
import org.example.librarymanagement.common.exception.ResourceNotFoundException;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;

/** Veb səhifələrdə istisnaları Azərbaycan dilində istifadəçi mesajına çevirir. */
@Component
@RequiredArgsConstructor
public class WebErrors {

    private static final Locale AZ = Locale.of("az");

    private final MessageSource messageSource;

    public String message(RuntimeException ex) {
        if (ex instanceof BusinessRuleException e) {
            return messageSource.getMessage(e.getCode().name(), e.getArgs(), AZ);
        }
        if (ex instanceof DuplicateResourceException e) {
            return messageSource.getMessage(e.getCode().name(), e.getArgs(), AZ);
        }
        if (ex instanceof ResourceNotFoundException e) {
            return messageSource.getMessage(CommonErrorCode.RESOURCE_NOT_FOUND.name(),
                    new Object[] {e.getResource().getDisplayName(), String.valueOf(e.getId())}, AZ);
        }
        throw ex;
    }
}
