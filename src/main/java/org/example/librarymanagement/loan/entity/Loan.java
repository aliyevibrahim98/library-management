package org.example.librarymanagement.loan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.example.librarymanagement.book.entity.Book;
import org.example.librarymanagement.common.exception.BusinessRuleException;
import org.example.librarymanagement.loan.enums.LoanErrorCode;
import org.example.librarymanagement.loan.enums.LoanStatus;
import org.example.librarymanagement.member.entity.Member;
import org.hibernate.Hibernate;

@Entity
@Table(name = "loans")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private LoanStatus status;

    @Column(name = "borrowed_at", nullable = false)
    private Instant borrowedAt;

    @Column(name = "returned_at")
    private Instant returnedAt;

    public Loan(Member member, Book book, Instant borrowedAt) {
        this.member = member;
        this.book = book;
        this.borrowedAt = borrowedAt;
        this.status = LoanStatus.ACTIVE;
    }

    public void markReturned(Instant returnedAt) {
        if (status != LoanStatus.ACTIVE) {
            throw new BusinessRuleException(LoanErrorCode.LOAN_ALREADY_RETURNED);
        }
        this.status = LoanStatus.RETURNED;
        this.returnedAt = returnedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) {
            return false;
        }
        Loan other = (Loan) o;
        return id != null && Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Hibernate.getClass(this).hashCode();
    }
}