package org.example.librarymanagement.loan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.example.librarymanagement.book.entity.Book;
import org.example.librarymanagement.book.repository.BookRepository;
import org.example.librarymanagement.common.exception.BusinessRuleException;
import org.example.librarymanagement.common.exception.ResourceNotFoundException;
import org.example.librarymanagement.loan.dto.CreateLoanRequest;
import org.example.librarymanagement.loan.dto.LoanResponse;
import org.example.librarymanagement.loan.entity.Loan;
import org.example.librarymanagement.loan.enums.LoanErrorCode;
import org.example.librarymanagement.loan.enums.LoanStatus;
import org.example.librarymanagement.loan.mapper.LoanMapper;
import org.example.librarymanagement.loan.repository.LoanRepository;
import org.example.librarymanagement.member.entity.Member;
import org.example.librarymanagement.member.repository.MemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class LoanServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");
    private static final long MEMBER_ID = 1L;
    private static final long BOOK_ID = 2L;

    @Mock
    private LoanRepository loanRepository;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private BookRepository bookRepository;

    private LoanService loanService;

    @BeforeEach
    void setUp() {
        loanService = new LoanService(loanRepository, memberRepository, bookRepository,
                new LoanMapper(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void borrow_success_createsActiveLoan_decrementsStock_andLocksMemberBeforeBook() {
        Member member = member();
        Book book = book(3);
        stubLocks(member, book);
        when(loanRepository.countByMemberIdAndStatus(MEMBER_ID, LoanStatus.ACTIVE)).thenReturn(0L);
        when(loanRepository.existsByMemberIdAndBookIdAndStatus(MEMBER_ID, BOOK_ID, LoanStatus.ACTIVE))
                .thenReturn(false);
        when(loanRepository.saveAndFlush(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));

        LoanResponse response = loanService.borrow(new CreateLoanRequest(MEMBER_ID, BOOK_ID));

        assertThat(response.status()).isEqualTo(LoanStatus.ACTIVE);
        assertThat(response.memberId()).isEqualTo(MEMBER_ID);
        assertThat(response.bookId()).isEqualTo(BOOK_ID);
        assertThat(response.borrowedAt()).isEqualTo(NOW);
        assertThat(response.returnedAt()).isNull();
        assertThat(book.getAvailableCopies()).isEqualTo(2);

        InOrder order = inOrder(memberRepository, bookRepository);
        order.verify(memberRepository).findByIdForUpdate(MEMBER_ID);
        order.verify(bookRepository).findByIdForUpdate(BOOK_ID);
    }

    @Test
    void borrow_memberNotFound_throwsAndNeverTouchesBook() {
        when(memberRepository.findByIdForUpdate(MEMBER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> loanService.borrow(new CreateLoanRequest(MEMBER_ID, BOOK_ID)))
                .isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(bookRepository);
    }

    @Test
    void borrow_bookNotFound_throws() {
        when(memberRepository.findByIdForUpdate(MEMBER_ID)).thenReturn(Optional.of(member()));
        when(bookRepository.findByIdForUpdate(BOOK_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> loanService.borrow(new CreateLoanRequest(MEMBER_ID, BOOK_ID)))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(loanRepository, never()).saveAndFlush(any());
    }

    @Test
    void borrow_threeActiveLoans_throwsLimitReached_andStockIsUntouched() {
        Book book = book(3);
        stubLocks(member(), book);
        when(loanRepository.countByMemberIdAndStatus(MEMBER_ID, LoanStatus.ACTIVE)).thenReturn(3L);

        assertThatThrownBy(() -> loanService.borrow(new CreateLoanRequest(MEMBER_ID, BOOK_ID)))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(ex -> ((BusinessRuleException) ex).getCode())
                .isEqualTo(LoanErrorCode.LOAN_LIMIT_REACHED);

        verify(loanRepository, never()).saveAndFlush(any());
        assertThat(book.getAvailableCopies()).isEqualTo(3);
    }

    @Test
    void borrow_sameBookAlreadyActive_throwsAlreadyBorrowed() {
        Book book = book(3);
        stubLocks(member(), book);
        when(loanRepository.countByMemberIdAndStatus(MEMBER_ID, LoanStatus.ACTIVE)).thenReturn(2L);
        when(loanRepository.existsByMemberIdAndBookIdAndStatus(MEMBER_ID, BOOK_ID, LoanStatus.ACTIVE))
                .thenReturn(true);

        assertThatThrownBy(() -> loanService.borrow(new CreateLoanRequest(MEMBER_ID, BOOK_ID)))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(ex -> ((BusinessRuleException) ex).getCode())
                .isEqualTo(LoanErrorCode.ALREADY_BORROWED);

        assertThat(book.getAvailableCopies()).isEqualTo(3);
    }

    @Test
    void borrow_noCopiesAvailable_throwsNoCopies() {
        Book book = book(1);
        book.decrementAvailable();
        stubLocks(member(), book);
        when(loanRepository.countByMemberIdAndStatus(MEMBER_ID, LoanStatus.ACTIVE)).thenReturn(0L);
        when(loanRepository.existsByMemberIdAndBookIdAndStatus(MEMBER_ID, BOOK_ID, LoanStatus.ACTIVE))
                .thenReturn(false);

        assertThatThrownBy(() -> loanService.borrow(new CreateLoanRequest(MEMBER_ID, BOOK_ID)))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(ex -> ((BusinessRuleException) ex).getCode())
                .isEqualTo(LoanErrorCode.NO_COPIES_AVAILABLE);

        verify(loanRepository, never()).saveAndFlush(any());
        assertThat(book.getAvailableCopies()).isZero();
    }

    @Test
    void borrow_uniqueIndexRace_isConvertedToAlreadyBorrowed() {
        stubLocks(member(), book(3));
        when(loanRepository.countByMemberIdAndStatus(MEMBER_ID, LoanStatus.ACTIVE)).thenReturn(0L);
        when(loanRepository.existsByMemberIdAndBookIdAndStatus(MEMBER_ID, BOOK_ID, LoanStatus.ACTIVE))
                .thenReturn(false);
        when(loanRepository.saveAndFlush(any(Loan.class)))
                .thenThrow(new DataIntegrityViolationException("uq_loans_active_member_book"));

        assertThatThrownBy(() -> loanService.borrow(new CreateLoanRequest(MEMBER_ID, BOOK_ID)))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(ex -> ((BusinessRuleException) ex).getCode())
                .isEqualTo(LoanErrorCode.ALREADY_BORROWED);
    }

    @Test
    void return_success_marksReturned_incrementsStock_andLocksMemberBookLoanInOrder() {
        Member member = member();
        Book book = book(3);
        book.decrementAvailable();
        Loan loan = new Loan(member, book, NOW.minusSeconds(3600));
        stubParties(10L);
        stubLocks(member, book);
        when(loanRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(loan));

        LoanResponse response = loanService.returnLoan(10L);

        assertThat(response.status()).isEqualTo(LoanStatus.RETURNED);
        assertThat(response.returnedAt()).isEqualTo(NOW);
        assertThat(book.getAvailableCopies()).isEqualTo(3);

        InOrder order = inOrder(memberRepository, bookRepository, loanRepository);
        order.verify(memberRepository).findByIdForUpdate(MEMBER_ID);
        order.verify(bookRepository).findByIdForUpdate(BOOK_ID);
        order.verify(loanRepository).findByIdForUpdate(10L);
    }

    @Test
    void return_alreadyReturned_throws_andStockIsUntouched() {
        Member member = member();
        Book book = book(3);
        Loan loan = new Loan(member, book, NOW.minusSeconds(3600));
        loan.markReturned(NOW.minusSeconds(60));
        stubParties(10L);
        stubLocks(member, book);
        when(loanRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(loan));

        assertThatThrownBy(() -> loanService.returnLoan(10L))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(ex -> ((BusinessRuleException) ex).getCode())
                .isEqualTo(LoanErrorCode.LOAN_ALREADY_RETURNED);

        assertThat(book.getAvailableCopies()).isEqualTo(3);
    }

    @Test
    void return_loanNotFound_throwsAndTakesNoLocks() {
        when(loanRepository.findPartiesById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> loanService.returnLoan(99L))
                .isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(memberRepository, bookRepository);
    }

    private void stubLocks(Member member, Book book) {
        when(memberRepository.findByIdForUpdate(MEMBER_ID)).thenReturn(Optional.of(member));
        when(bookRepository.findByIdForUpdate(BOOK_ID)).thenReturn(Optional.of(book));
    }

    private void stubParties(Long loanId) {
        LoanRepository.LoanParties parties = mock(LoanRepository.LoanParties.class);
        when(parties.getMemberId()).thenReturn(MEMBER_ID);
        when(parties.getBookId()).thenReturn(BOOK_ID);
        when(loanRepository.findPartiesById(loanId)).thenReturn(Optional.of(parties));
    }

    private Member member() {
        Member member = new Member("Ali", "Aliyev", "ali@example.com");
        ReflectionTestUtils.setField(member, "id", MEMBER_ID);
        return member;
    }

    private Book book(int total) {
        Book book = new Book("978-1", "Clean Code", "Robert Martin", total);
        ReflectionTestUtils.setField(book, "id", BOOK_ID);
        return book;
    }
}