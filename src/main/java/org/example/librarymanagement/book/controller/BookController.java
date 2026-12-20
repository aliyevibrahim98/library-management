package org.example.librarymanagement.book.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.book.dto.BookResponse;
import org.example.librarymanagement.book.dto.CreateBookRequest;
import org.example.librarymanagement.book.dto.UpdateBookRequest;
import org.example.librarymanagement.book.service.BookService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/books")
@RequiredArgsConstructor
@Tag(name = "Books", description = "Kitabların idarə olunması")
public class BookController {

    private final BookService bookService;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Yeni kitab yarat",
            description = "availableCopies avtomatik totalCopies-ə bərabər olur.")
    @ApiResponse(responseCode = "201", description = "Kitab yaradıldı")
    @ApiResponse(responseCode = "400", description = "Validasiya xətası")
    @ApiResponse(responseCode = "409", description = "DUPLICATE_ISBN")
    public BookResponse create(@Valid @RequestBody CreateBookRequest request) {
        return bookService.create(request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Kitabı ID ilə tap")
    @ApiResponse(responseCode = "200", description = "Tapıldı")
    @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND")
    public BookResponse getById(@PathVariable Long id) {
        return bookService.getById(id);
    }

    @GetMapping
    @Operation(summary = "Kitabların siyahısı (səhifələnmiş)",
            description = "page, size (max 100), sort parametrləri dəstəklənir.")
    @ApiResponse(responseCode = "200", description = "Siyahı")
    public Page<BookResponse> getAll(@ParameterObject Pageable pageable) {
        return bookService.getAll(pageable);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Kitabı yenilə",
            description = "totalCopies aktiv icarə sayından az ola bilməz; availableCopies avtomatik yenidən hesablanır.")
    @ApiResponse(responseCode = "200", description = "Yeniləndi")
    @ApiResponse(responseCode = "400", description = "Validasiya xətası")
    @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND")
    @ApiResponse(responseCode = "409", description = "DUPLICATE_ISBN və ya INVALID_TOTAL_COPIES")
    public BookResponse update(@PathVariable Long id, @Valid @RequestBody UpdateBookRequest request) {
        return bookService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Kitabı sil", description = "İcarə tarixçəsi olan kitab silinmir.")
    @ApiResponse(responseCode = "204", description = "Silindi")
    @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND")
    @ApiResponse(responseCode = "409", description = "DELETE_BLOCKED_BY_HISTORY")
    public void delete(@PathVariable Long id) {
        bookService.delete(id);
    }
}