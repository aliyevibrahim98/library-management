package org.example.librarymanagement.web.support;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.example.librarymanagement.book.entity.Book;
import org.example.librarymanagement.book.repository.BookRepository;
import org.example.librarymanagement.loan.dto.LoanResponse;
import org.example.librarymanagement.loan.enums.LoanStatus;
import org.example.librarymanagement.loan.service.LoanService;
import org.example.librarymanagement.member.entity.Member;
import org.example.librarymanagement.member.repository.MemberRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** İcarə siyahısını səhifədə göstərmək üçün kitab adı və üzv adı ilə zənginləşdirir. */
@Service
@RequiredArgsConstructor
public class LoanViewService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Baku");
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final LoanService loanService;
    private final BookRepository bookRepository;
    private final MemberRepository memberRepository;

    @Transactional(readOnly = true)
    public Page<LoanRow> list(Long memberId, LoanStatus status, Pageable pageable) {
        Page<LoanResponse> loans = loanService.getAll(memberId, status, pageable);

        Set<Long> bookIds = loans.stream().map(LoanResponse::bookId).collect(Collectors.toSet());
        Set<Long> memberIds = loans.stream().map(LoanResponse::memberId).collect(Collectors.toSet());
        Map<Long, String> bookTitles = bookRepository.findAllById(bookIds).stream()
                .collect(Collectors.toMap(Book::getId, Book::getTitle));
        Map<Long, String> memberNames = memberRepository.findAllById(memberIds).stream()
                .collect(Collectors.toMap(Member::getId, m -> m.getFirstName() + " " + m.getLastName()));

        return loans.map(loan -> new LoanRow(loan.id(), loan.memberId(),
                memberNames.getOrDefault(loan.memberId(), "-"),
                loan.bookId(), bookTitles.getOrDefault(loan.bookId(), "-"),
                loan.status(), format(loan.borrowedAt()), format(loan.returnedAt())));
    }

    private String format(Instant instant) {
        return instant == null ? "" : FORMAT.format(instant.atZone(ZONE));
    }
}
