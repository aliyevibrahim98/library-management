package org.example.librarymanagement.loan.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

import org.example.librarymanagement.AbstractIntegrationTest;
import org.example.librarymanagement.book.entity.Book;
import org.example.librarymanagement.book.repository.BookRepository;
import org.example.librarymanagement.common.exception.BusinessRuleException;
import org.example.librarymanagement.loan.dto.CreateLoanRequest;
import org.example.librarymanagement.loan.dto.LoanResponse;
import org.example.librarymanagement.loan.enums.LoanErrorCode;
import org.example.librarymanagement.loan.enums.LoanStatus;
import org.example.librarymanagement.loan.repository.LoanRepository;
import org.example.librarymanagement.member.entity.Member;
import org.example.librarymanagement.member.repository.MemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;


class LoanConcurrencyIntegrationTest extends AbstractIntegrationTest {

    private static final String OK = "OK";

    @Autowired
    private LoanService loanService;

    @Autowired
    private LoanRepository loanRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private BookRepository bookRepository;

    @BeforeEach
    void cleanDatabase() {
        loanRepository.deleteAll();
        memberRepository.deleteAll();
        bookRepository.deleteAll();
    }

    @Test
    void parallelBorrow_ofLastCopy_onlyOneMemberSucceeds() throws Exception {
        Long bookId = saveBook("978-LAST", 1);
        List<Callable<String>> tasks = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            Long memberId = saveMember("last" + i + "@example.com");
            tasks.add(() -> tryBorrow(memberId, bookId));
        }

        List<String> results = runInParallel(tasks);

        assertThat(count(results, OK)).isEqualTo(1);
        assertThat(count(results, LoanErrorCode.NO_COPIES_AVAILABLE.name())).isEqualTo(7);
        assertThat(available(bookId)).isZero();
        assertThat(activeCountOfBook(bookId)).isEqualTo(1);
    }

    @Test
    void parallelBorrow_bySameMember_neverExceedsThreeActiveLoans() throws Exception {
        Long memberId = saveMember("limit@example.com");
        List<Long> bookIds = new ArrayList<>();
        List<Callable<String>> tasks = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Long bookId = saveBook("978-LIM" + i, 2);
            bookIds.add(bookId);
            tasks.add(() -> tryBorrow(memberId, bookId));
        }

        List<String> results = runInParallel(tasks);

        assertThat(count(results, OK)).isEqualTo(3);
        assertThat(count(results, LoanErrorCode.LOAN_LIMIT_REACHED.name())).isEqualTo(3);
        assertThat(loanRepository.countByMemberIdAndStatus(memberId, LoanStatus.ACTIVE)).isEqualTo(3);
        int totalAvailable = bookIds.stream().mapToInt(this::available).sum();
        assertThat(totalAvailable).isEqualTo(6 * 2 - 3);
    }

    @Test
    void parallelBorrow_ofSameBookBySameMember_onlyOneSucceeds() throws Exception {
        Long memberId = saveMember("same@example.com");
        Long bookId = saveBook("978-SAME", 5);
        List<Callable<String>> tasks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            tasks.add(() -> tryBorrow(memberId, bookId));
        }

        List<String> results = runInParallel(tasks);

        assertThat(count(results, OK)).isEqualTo(1);
        assertThat(count(results, LoanErrorCode.ALREADY_BORROWED.name())).isEqualTo(3);
        assertThat(available(bookId)).isEqualTo(4);
    }

    @Test
    void parallelBorrowAndReturn_keepStockConsistent_overManyRounds() throws Exception {
        for (int round = 0; round < 20; round++) {
            cleanDatabase();
            Long memberA = saveMember("a@example.com");
            Long memberB = saveMember("b@example.com");
            Long bookId = saveBook("978-BR", 1);
            Long loanOfA = loanService.borrow(new CreateLoanRequest(memberA, bookId)).id();

            List<Callable<String>> tasks = List.of(
                    () -> tryReturn(loanOfA),
                    () -> tryBorrow(memberB, bookId));
            List<String> results = runInParallel(tasks);

            assertThat(results.get(0)).isEqualTo(OK);
            String borrowResult = results.get(1);
            int active = activeCountOfBook(bookId);
            if (OK.equals(borrowResult)) {
                assertThat(active).isEqualTo(1);
                assertThat(available(bookId)).isZero();
            } else {
                assertThat(borrowResult).isEqualTo(LoanErrorCode.NO_COPIES_AVAILABLE.name());
                assertThat(active).isZero();
                assertThat(available(bookId)).isEqualTo(1);
            }
        }
    }

    @Test
    void parallelReturn_ofSameLoan_incrementsStockOnlyOnce() throws Exception {
        Long memberId = saveMember("ret@example.com");
        Long bookId = saveBook("978-RET", 3);
        Long loanId = loanService.borrow(new CreateLoanRequest(memberId, bookId)).id();
        List<Callable<String>> tasks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            tasks.add(() -> tryReturn(loanId));
        }

        List<String> results = runInParallel(tasks);

        assertThat(count(results, OK)).isEqualTo(1);
        assertThat(count(results, LoanErrorCode.LOAN_ALREADY_RETURNED.name())).isEqualTo(3);
        assertThat(available(bookId)).isEqualTo(3);
    }

    @Test
    @Timeout(120)
    void mixedParallelBorrowsAndReturns_neverDeadlock_andStockEndsConsistent() throws Exception {
        List<Long> memberIds = new ArrayList<>();
        List<Long> bookIds = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            memberIds.add(saveMember("stress" + i + "@example.com"));
            bookIds.add(saveBook("978-ST" + i, 2));
        }

        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int t = 0; t < 8; t++) {
            tasks.add(() -> {
                int successes = 0;
                for (int i = 0; i < 25; i++) {
                    Long memberId = memberIds.get(ThreadLocalRandom.current().nextInt(memberIds.size()));
                    Long bookId = bookIds.get(ThreadLocalRandom.current().nextInt(bookIds.size()));
                    try {
                        LoanResponse loan = loanService.borrow(new CreateLoanRequest(memberId, bookId));
                        loanService.returnLoan(loan.id());
                        successes++;
                    } catch (BusinessRuleException expected) {
                    }
                }
                return successes;
            });
        }

        List<Integer> successes = runInParallel(tasks);

        assertThat(successes.stream().mapToInt(Integer::intValue).sum()).isPositive();
        assertThat(loanRepository.countByMemberIdAndStatus(memberIds.get(0), LoanStatus.ACTIVE)).isZero();
        for (Long bookId : bookIds) {
            assertThat(activeCountOfBook(bookId)).isZero();
            assertThat(available(bookId)).isEqualTo(2);
        }
        for (Long memberId : memberIds) {
            assertThat(loanRepository.countByMemberIdAndStatus(memberId, LoanStatus.ACTIVE)).isZero();
        }
    }

    private <T> List<T> runInParallel(List<Callable<T>> tasks) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(tasks.size());
        try {
            CountDownLatch ready = new CountDownLatch(tasks.size());
            CountDownLatch start = new CountDownLatch(1);
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return task.call();
                }));
            }
            ready.await();
            start.countDown();

            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(90, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            executor.shutdownNow();
        }
    }

    private String tryBorrow(Long memberId, Long bookId) {
        try {
            loanService.borrow(new CreateLoanRequest(memberId, bookId));
            return OK;
        } catch (BusinessRuleException ex) {
            return ex.getCode().name();
        }
    }

    private String tryReturn(Long loanId) {
        try {
            loanService.returnLoan(loanId);
            return OK;
        } catch (BusinessRuleException ex) {
            return ex.getCode().name();
        }
    }

    private long count(List<String> results, String value) {
        return Collections.frequency(results, value);
    }

    private int activeCountOfBook(Long bookId) {
        return (int) loanRepository.countByBookIdAndStatus(bookId, LoanStatus.ACTIVE);
    }

    private int available(Long bookId) {
        return bookRepository.findById(bookId).orElseThrow().getAvailableCopies();
    }

    private Long saveMember(String email) {
        return memberRepository.saveAndFlush(new Member("Ali", "Aliyev", email)).getId();
    }

    private Long saveBook(String isbn, int total) {
        return bookRepository.saveAndFlush(new Book(isbn, "Title", "Author", total)).getId();
    }
}