package org.example.librarymanagement.common.exception;

import lombok.Getter;

@Getter
public class ResourceNotFoundException extends RuntimeException {

    private final ResourceType resource;
    private final Object id;

    public ResourceNotFoundException(ResourceType resource, Object id) {
        super(resource.getDisplayName() + " not found: " + id);
        this.resource = resource;
        this.id = id;
    }
}
