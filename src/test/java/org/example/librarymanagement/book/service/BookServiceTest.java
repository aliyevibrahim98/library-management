package org.example.librarymanagement.book.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

import java.util.Optional;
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
import org.example.librarymanagement.loan.enums.LoanStatus;
import org.example.librarymanagement.loan.repository.LoanRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class BookServiceTest {

    @Mock
    private BookRepository bookRepository;

    @Mock
    private LoanRepository loanRepository;

    @Spy
    private BookMapper bookMapper = new BookMapper();

    @InjectMocks
    private BookService bookService;

    @Test
    void create_setsAvailableCopiesEqualToTotal() {
        CreateBookRequest request = new CreateBookRequest("978-1", "Clean Code", "Robert Martin", 5);
        when(bookRepository.existsByIsbn("978-1")).thenReturn(false);
        when(bookRepository.saveAndFlush(any(Book.class))).thenAnswer(inv -> inv.getArgument(0));

        BookResponse response = bookService.create(request);

        assertThat(response.isbn()).isEqualTo("978-1");
        assertThat(response.totalCopies()).isEqualTo(5);
        assertThat(response.availableCopies()).isEqualTo(5);
    }

    @Test
    void create_duplicateIsbn_throwsAndDoesNotSave() {
        CreateBookRequest request = new CreateBookRequest("978-1", "Clean Code", "Robert Martin", 5);
        when(bookRepository.existsByIsbn("978-1")).thenReturn(true);

        assertThatThrownBy(() -> bookService.create(request))
                .isInstanceOf(DuplicateResourceException.class)
                .extracting(ex -> ((DuplicateResourceException) ex).getCode())
                .isEqualTo(BookErrorCode.DUPLICATE_ISBN);

        verify(bookRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_uniqueConstraintRace_isConvertedToDuplicateIsbn() {
        CreateBookRequest request = new CreateBookRequest("978-1", "Clean Code", "Robert Martin", 5);
        when(bookRepository.existsByIsbn("978-1")).thenReturn(false);
        when(bookRepository.saveAndFlush(any(Book.class)))
                .thenThrow(new DataIntegrityViolationException("uq_books_isbn"));

        assertThatThrownBy(() -> bookService.create(request))
                .isInstanceOf(DuplicateResourceException.class)
                .extracting(ex -> ((DuplicateResourceException) ex).getCode())
                .isEqualTo(BookErrorCode.DUPLICATE_ISBN);
    }

    @Test
    void getById_notFound_throwsResourceNotFound() {
        when(bookRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookService.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void update_increasingTotal_recalculatesAvailable() {
        Book book = bookWithThreeActiveLoans();
        when(bookRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(book));
        when(bookRepository.existsByIsbnAndIdNot("978-NEW", 1L)).thenReturn(false);
        when(loanRepository.countByBookIdAndStatus(1L, LoanStatus.ACTIVE)).thenReturn(3L);
        when(bookRepository.saveAndFlush(any(Book.class))).thenAnswer(inv -> inv.getArgument(0));

        BookResponse response = bookService.update(1L,
                new UpdateBookRequest("978-NEW", "New Title", "New Author", 10));

        assertThat(response.isbn()).isEqualTo("978-NEW");
        assertThat(response.title()).isEqualTo("New Title");
        assertThat(response.author()).isEqualTo("New Author");
        assertThat(response.totalCopies()).isEqualTo(10);
        assertThat(response.availableCopies()).isEqualTo(7);
    }

    @Test
    void update_totalBelowActiveLoans_throwsInvalidTotalCopies() {
        Book book = bookWithThreeActiveLoans();
        when(bookRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(book));
        when(bookRepository.existsByIsbnAndIdNot("978-1", 1L)).thenReturn(false);
        when(loanRepository.countByBookIdAndStatus(1L, LoanStatus.ACTIVE)).thenReturn(3L);

        assertThatThrownBy(() -> bookService.update(1L,
                new UpdateBookRequest("978-1", "Title", "Author", 2)))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(ex -> {
                    BusinessRuleException bre = (BusinessRuleException) ex;
                    assertThat(bre.getCode()).isEqualTo(BookErrorCode.INVALID_TOTAL_COPIES);
                    assertThat(bre.getArgs()).containsExactly("3");
                });

        verify(bookRepository, never()).saveAndFlush(any());
        assertThat(book.getTotalCopies()).isEqualTo(5);
        assertThat(book.getAvailableCopies()).isEqualTo(2);
    }

    @Test
    void update_duplicateIsbn_throws() {
        Book book = bookWithThreeActiveLoans();
        when(bookRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(book));
        when(bookRepository.existsByIsbnAndIdNot("978-TAKEN", 1L)).thenReturn(true);

        assertThatThrownBy(() -> bookService.update(1L,
                new UpdateBookRequest("978-TAKEN", "Title", "Author", 5)))
                .isInstanceOf(DuplicateResourceException.class);

        verify(bookRepository, never()).saveAndFlush(any());
    }

    @Test
    void update_notFound_throwsResourceNotFound() {
        when(bookRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookService.update(99L,
                new UpdateBookRequest("978-1", "Title", "Author", 5)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void delete_existingBook_deletesIt() {
        Book book = bookWithThreeActiveLoans();
        when(bookRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(book));
        when(loanRepository.existsByBookId(1L)).thenReturn(false);

        bookService.delete(1L);

        verify(bookRepository).delete(book);
        verify(bookRepository).flush();
    }

    @Test
    void delete_notFound_throwsAndDeletesNothing() {
        when(bookRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookService.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(bookRepository, never()).delete(any());
    }

    @Test
    void delete_withLoanHistory_throwsDeleteBlockedAndDeletesNothing() {
        Book book = bookWithThreeActiveLoans();
        when(bookRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(book));
        when(loanRepository.existsByBookId(1L)).thenReturn(true);

        assertThatThrownBy(() -> bookService.delete(1L))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(ex -> ((BusinessRuleException) ex).getCode())
                .isEqualTo(BookErrorCode.DELETE_BLOCKED_BY_HISTORY);

        verify(bookRepository, never()).delete(any());
    }

    @Test
    void delete_foreignKeyViolation_isConvertedToDeleteBlocked() {
        Book book = bookWithThreeActiveLoans();
        when(bookRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(book));
        when(loanRepository.existsByBookId(1L)).thenReturn(false);
        doThrow(new DataIntegrityViolationException("fk_loans_book")).when(bookRepository).flush();

        assertThatThrownBy(() -> bookService.delete(1L))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(ex -> ((BusinessRuleException) ex).getCode())
                .isEqualTo(BookErrorCode.DELETE_BLOCKED_BY_HISTORY);
    }

    private Book bookWithThreeActiveLoans() {
        Book book = new Book("978-1", "Clean Code", "Robert Martin", 5);
        ReflectionTestUtils.setField(book, "id", 1L);
        book.decrementAvailable();
        book.decrementAvailable();
        book.decrementAvailable();
        return book;
    }
}