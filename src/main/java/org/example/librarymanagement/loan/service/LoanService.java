package org.example.librarymanagement.loan.service;

import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.book.entity.Book;
import org.example.librarymanagement.book.repository.BookRepository;
import org.example.librarymanagement.common.exception.BusinessRuleException;
import org.example.librarymanagement.common.exception.ResourceNotFoundException;
import org.example.librarymanagement.common.exception.ResourceType;
import org.example.librarymanagement.loan.dto.CreateLoanRequest;
import org.example.librarymanagement.loan.dto.LoanResponse;
import org.example.librarymanagement.loan.entity.Loan;
import org.example.librarymanagement.loan.enums.LoanErrorCode;
import org.example.librarymanagement.loan.enums.LoanStatus;
import org.example.librarymanagement.loan.mapper.LoanMapper;
import org.example.librarymanagement.loan.repository.LoanRepository;
import org.example.librarymanagement.member.entity.Member;
import org.example.librarymanagement.member.repository.MemberRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LoanService {
    private static final int MAX_ACTIVE_LOANS = 3;

    private final LoanRepository loanRepository;
    private final MemberRepository memberRepository;
    private final BookRepository bookRepository;
    private final LoanMapper loanMapper;
    private final Clock clock;

    @Transactional
    public LoanResponse borrow(CreateLoanRequest request) {
        Member member = memberRepository.findByIdForUpdate(request.memberId())
                .orElseThrow(() -> new ResourceNotFoundException(ResourceType.MEMBER, request.memberId()));
        Book book = bookRepository.findByIdForUpdate(request.bookId())
                .orElseThrow(() -> new ResourceNotFoundException(ResourceType.BOOK, request.bookId()));

        if (loanRepository.countByMemberIdAndStatus(member.getId(), LoanStatus.ACTIVE) >= MAX_ACTIVE_LOANS) {
            throw new BusinessRuleException(LoanErrorCode.LOAN_LIMIT_REACHED);
        }
        if (loanRepository.existsByMemberIdAndBookIdAndStatus(member.getId(), book.getId(), LoanStatus.ACTIVE)) {
            throw new BusinessRuleException(LoanErrorCode.ALREADY_BORROWED);
        }
        if (book.getAvailableCopies() == 0) {
            throw new BusinessRuleException(LoanErrorCode.NO_COPIES_AVAILABLE);
        }

        Loan loan = new Loan(member, book, Instant.now(clock));
        book.decrementAvailable();
        try {
            loan = loanRepository.saveAndFlush(loan);
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessRuleException(LoanErrorCode.ALREADY_BORROWED);
        }
        return loanMapper.toResponse(loan);
    }

    @Transactional
    public LoanResponse returnLoan(Long loanId) {
        LoanRepository.LoanParties parties = loanRepository.findPartiesById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException(ResourceType.LOAN, loanId));

        memberRepository.findByIdForUpdate(parties.getMemberId())
                .orElseThrow(() -> new ResourceNotFoundException(ResourceType.MEMBER, parties.getMemberId()));
        Book book = bookRepository.findByIdForUpdate(parties.getBookId())
                .orElseThrow(() -> new ResourceNotFoundException(ResourceType.BOOK, parties.getBookId()));
        Loan loan = loanRepository.findByIdForUpdate(loanId)
                .orElseThrow(() -> new ResourceNotFoundException(ResourceType.LOAN, loanId));

        loan.markReturned(Instant.now(clock));
        book.incrementAvailable();
        return loanMapper.toResponse(loan);
    }

    @Transactional(readOnly = true)
    public LoanResponse getById(Long id) {
        return loanMapper.toResponse(loanRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(ResourceType.LOAN, id)));
    }

    @Transactional(readOnly = true)
    public Page<LoanResponse> getAll(Long memberId, LoanStatus status, Pageable pageable) {
        return loanRepository.search(memberId, status, pageable).map(loanMapper::toResponse);
    }
}