package org.example.librarymanagement.loan.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.example.librarymanagement.loan.entity.Loan;
import org.example.librarymanagement.loan.enums.LoanStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    interface LoanParties {
        Long getMemberId();

        Long getBookId();
    }

    @Query("select l.member.id as memberId, l.book.id as bookId from Loan l where l.id = :id")
    Optional<LoanParties> findPartiesById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Loan l where l.id = :id")
    Optional<Loan> findByIdForUpdate(@Param("id") Long id);

    long countByMemberIdAndStatus(Long memberId, LoanStatus status);

    long countByBookIdAndStatus(Long bookId, LoanStatus status);

    boolean existsByMemberIdAndBookIdAndStatus(Long memberId, Long bookId, LoanStatus status);

    boolean existsByMemberId(Long memberId);

    boolean existsByBookId(Long bookId);

    @Query("""
            select l from Loan l
            where (:memberId is null or l.member.id = :memberId)
              and (:status is null or l.status = :status)
            """)
    Page<Loan> search(@Param("memberId") Long memberId,
                      @Param("status") LoanStatus status,
                      Pageable pageable);
}