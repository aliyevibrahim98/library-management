package org.example.librarymanagement.book.service;

import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.book.dto.BookResponse;
import org.example.librarymanagement.book.dto.CreateBookRequest;
import org.example.librarymanagement.book.dto.UpdateBookRequest;
import org.example.librarymanagement.book.entity.Book;
import org.example.librarymanagement.book.enums.BookErrorCode;
import org.example.librarymanagement.book.mapper.BookMapper;
import org.example.librarymanagement.book.repository.BookRepository;
import org.example.librarymanagement.common.exception.BusinessRuleException;
import org.example.librarymanagement.common.exception.DuplicateResourceException;
import org.example.librarymanagement.common.exception.ResourceNotFoundException;
import org.example.librarymanagement.common.exception.ResourceType;
import org.example.librarymanagement.loan.enums.LoanStatus;
import org.example.librarymanagement.loan.repository.LoanRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BookService {

    private final BookRepository bookRepository;
    private final LoanRepository loanRepository;
    private final BookMapper bookMapper;

    @Transactional
    public BookResponse create(CreateBookRequest request) {
        if (bookRepository.existsByIsbn(request.isbn())) {
            throw new DuplicateResourceException(BookErrorCode.DUPLICATE_ISBN, request.isbn());
        }
        Book book = bookMapper.toEntity(request);
        return bookMapper.toResponse(saveAndFlushUnique(book, request.isbn()));
    }

    @Transactional(readOnly = true)
    public BookResponse getById(Long id) {
        return bookMapper.toResponse(findOrThrow(id));
    }

    @Transactional(readOnly = true)
    public Page<BookResponse> getAll(Pageable pageable) {
        return bookRepository.findAll(pageable).map(bookMapper::toResponse);
    }

    @Transactional
    public BookResponse update(Long id, UpdateBookRequest request) {
        Book book = bookRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(ResourceType.BOOK, id));

        if (bookRepository.existsByIsbnAndIdNot(request.isbn(), id)) {
            throw new DuplicateResourceException(BookErrorCode.DUPLICATE_ISBN, request.isbn());
        }

        int activeLoanCount = (int) loanRepository.countByBookIdAndStatus(id, LoanStatus.ACTIVE);
        if (request.totalCopies() < activeLoanCount) {
            throw new BusinessRuleException(BookErrorCode.INVALID_TOTAL_COPIES, String.valueOf(activeLoanCount));
        }

        book.setIsbn(request.isbn());
        book.setTitle(request.title());
        book.setAuthor(request.author());
        book.changeTotalCopies(request.totalCopies(), activeLoanCount);

        return bookMapper.toResponse(saveAndFlushUnique(book, request.isbn()));
    }

    @Transactional
    public void delete(Long id) {
        Book book = bookRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(ResourceType.BOOK, id));

        if (loanRepository.existsByBookId(id)) {
            throw new BusinessRuleException(BookErrorCode.DELETE_BLOCKED_BY_HISTORY);
        }
        try {
            bookRepository.delete(book);
            bookRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessRuleException(BookErrorCode.DELETE_BLOCKED_BY_HISTORY);
        }
    }

    private Book findOrThrow(Long id) {
        return bookRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ResourceType.BOOK, id));
    }

    private Book saveAndFlushUnique(Book book, String isbn) {
        try {
            return bookRepository.saveAndFlush(book);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException(BookErrorCode.DUPLICATE_ISBN, isbn);
        }
    }
}