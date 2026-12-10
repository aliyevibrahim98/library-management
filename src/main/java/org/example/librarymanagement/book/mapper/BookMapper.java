package org.example.librarymanagement.book.mapper;

import org.example.librarymanagement.book.dto.BookResponse;
import org.example.librarymanagement.book.dto.CreateBookRequest;
import org.example.librarymanagement.book.entity.Book;
import org.springframework.stereotype.Component;

@Component
public class BookMapper {

    public Book toEntity(CreateBookRequest request) {
        return new Book(request.isbn(), request.title(), request.author(), request.totalCopies());
    }

    public BookResponse toResponse(Book book) {
        return new BookResponse(
                book.getId(),
                book.getIsbn(),
                book.getTitle(),
                book.getAuthor(),
                book.getTotalCopies(),
                book.getAvailableCopies());
    }
}