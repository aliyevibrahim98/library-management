package org.example.librarymanagement.book.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateBookRequest(
        @NotBlank(message = "{book.isbn.required}")
        @Size(max = 32, message = "{book.isbn.size}")
        String isbn,

        @NotBlank(message = "{book.title.required}")
        @Size(max = 255, message = "{book.title.size}")
        String title,

        @NotBlank(message = "{book.author.required}")
        @Size(max = 255, message = "{book.author.size}")
        String author,

        @NotNull(message = "{book.totalCopies.required}")
        @Min(value = 0, message = "{book.totalCopies.min}")
        Integer totalCopies) {
}