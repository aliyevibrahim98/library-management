package org.example.librarymanagement.loan.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.example.librarymanagement.AbstractIntegrationTest;
import org.example.librarymanagement.book.entity.Book;
import org.example.librarymanagement.book.repository.BookRepository;
import org.example.librarymanagement.loan.repository.LoanRepository;
import org.example.librarymanagement.member.entity.Member;
import org.example.librarymanagement.member.repository.MemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
class LoanControllerIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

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
    void borrow_returns201_andDecrementsStock() throws Exception {
        Long memberId = saveMember("ali@example.com");
        Long bookId = saveBook("978-1", 3);

        mockMvc.perform(post("/api/v1/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loanJson(memberId, bookId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.memberId").value(memberId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.borrowedAt").exists())
                .andExpect(jsonPath("$.returnedAt").doesNotExist());

        assertThat(available(bookId)).isEqualTo(2);
    }

    @Test
    void borrow_memberNotFound_returns404() throws Exception {
        Long bookId = saveBook("978-1", 3);

        mockMvc.perform(post("/api/v1/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loanJson(999999L, bookId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Member not found: 999999"));

        assertThat(available(bookId)).isEqualTo(3);
    }

    @Test
    void borrow_bookNotFound_returns404() throws Exception {
        Long memberId = saveMember("ali@example.com");

        mockMvc.perform(post("/api/v1/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loanJson(memberId, 999999L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Book not found: 999999"));
    }

    @Test
    void borrow_fourthActiveLoan_returns409InAzerbaijani_andStockUntouched() throws Exception {
        Long memberId = saveMember("ali@example.com");
        borrowNewBooks(memberId, 3);
        Long fourthBook = saveBook("978-4", 2);

        mockMvc.perform(post("/api/v1/loans")
                        .header("Accept-Language", "az")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loanJson(memberId, fourthBook)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LOAN_LIMIT_REACHED"))
                .andExpect(jsonPath("$.message").value("Üzv aktiv icarələrin maksimum sayına çatıb"));

        assertThat(available(fourthBook)).isEqualTo(2);
        assertThat(loanRepository.count()).isEqualTo(3);
    }

    @Test
    void borrow_returnedLoansDoNotCountTowardLimit() throws Exception {
        Long memberId = saveMember("ali@example.com");
        Long[] loanIds = borrowNewBooks(memberId, 3);
        Long fourthBook = saveBook("978-4", 1);

        mockMvc.perform(post("/api/v1/loans/{id}/return", loanIds[0]))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loanJson(memberId, fourthBook)))
                .andExpect(status().isCreated());
    }

    @Test
    void borrow_sameBookTwice_returns409_andStockUntouched() throws Exception {
        Long memberId = saveMember("ali@example.com");
        Long bookId = saveBook("978-1", 3);
        borrow(memberId, bookId);

        mockMvc.perform(post("/api/v1/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loanJson(memberId, bookId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_BORROWED"));

        assertThat(available(bookId)).isEqualTo(2);
    }

    @Test
    void borrow_sameBookAgainAfterReturn_isAllowed() throws Exception {
        Long memberId = saveMember("ali@example.com");
        Long bookId = saveBook("978-1", 1);
        Long loanId = borrow(memberId, bookId);

        mockMvc.perform(post("/api/v1/loans/{id}/return", loanId))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loanJson(memberId, bookId)))
                .andExpect(status().isCreated());

        assertThat(available(bookId)).isZero();
    }

    @Test
    void borrow_noCopies_returns409InRussian() throws Exception {
        Long first = saveMember("first@example.com");
        Long second = saveMember("second@example.com");
        Long bookId = saveBook("978-1", 1);
        borrow(first, bookId);

        mockMvc.perform(post("/api/v1/loans")
                        .header("Accept-Language", "ru")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loanJson(second, bookId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NO_COPIES_AVAILABLE"))
                .andExpect(jsonPath("$.message").value("Свободных экземпляров этой книги нет"));

        assertThat(available(bookId)).isZero();
    }

    @ParameterizedTest
    @CsvSource({
            "en, Member ID is required",
            "az, Üzv ID məcburidir",
            "ru, ID участника обязателен"
    })
    void borrow_missingMemberId_returns400WithLocalizedFieldError(String lang, String expectedMessage)
            throws Exception {
        mockMvc.perform(post("/api/v1/loans")
                        .header("Accept-Language", lang)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(1))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("memberId"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value(expectedMessage));
    }

    @Test
    void return_marksReturned_andRestoresStock() throws Exception {
        Long memberId = saveMember("ali@example.com");
        Long bookId = saveBook("978-1", 2);
        Long loanId = borrow(memberId, bookId);
        assertThat(available(bookId)).isEqualTo(1);

        mockMvc.perform(post("/api/v1/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETURNED"))
                .andExpect(jsonPath("$.returnedAt").exists());

        assertThat(available(bookId)).isEqualTo(2);
    }

    @Test
    void return_twice_returns409_andStockIsNotIncrementedTwice() throws Exception {
        Long memberId = saveMember("ali@example.com");
        Long bookId = saveBook("978-1", 2);
        Long loanId = borrow(memberId, bookId);
        mockMvc.perform(post("/api/v1/loans/{id}/return", loanId)).andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/loans/{id}/return", loanId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LOAN_ALREADY_RETURNED"));

        assertThat(available(bookId)).isEqualTo(2);
    }

    @Test
    void return_notFound_returns404() throws Exception {
        mockMvc.perform(post("/api/v1/loans/{id}/return", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Loan not found: 999999"));
    }

    @Test
    void getById_returnsLoan() throws Exception {
        Long memberId = saveMember("ali@example.com");
        Long bookId = saveBook("978-1", 1);
        Long loanId = borrow(memberId, bookId);

        mockMvc.perform(get("/api/v1/loans/{id}", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void getById_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/v1/loans/{id}", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void getAll_filtersByMemberAndStatus_andWorksWithNullFilters() throws Exception {
        Long alice = saveMember("alice@example.com");
        Long bob = saveMember("bob@example.com");
        Long book1 = saveBook("978-1", 5);
        Long book2 = saveBook("978-2", 5);

        borrow(alice, book1);
        Long aliceSecond = borrow(alice, book2);
        borrow(bob, book1);
        mockMvc.perform(post("/api/v1/loans/{id}/return", aliceSecond)).andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/loans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));

        mockMvc.perform(get("/api/v1/loans").param("memberId", alice.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(get("/api/v1/loans").param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(get("/api/v1/loans")
                        .param("memberId", alice.toString())
                        .param("status", "RETURNED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(aliceSecond));

        mockMvc.perform(get("/api/v1/loans").param("size", "1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void getAll_invalidStatus_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/loans").param("status", "XYZ"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void deleteBook_withReturnedLoanHistory_returns409() throws Exception {
        Long memberId = saveMember("ali@example.com");
        Long bookId = saveBook("978-1", 1);
        Long loanId = borrow(memberId, bookId);
        mockMvc.perform(post("/api/v1/loans/{id}/return", loanId)).andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/books/{id}", bookId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DELETE_BLOCKED_BY_HISTORY"))
                .andExpect(jsonPath("$.message")
                        .value("Cannot delete: related loan records exist"));

        assertThat(bookRepository.existsById(bookId)).isTrue();
    }

    @Test
    void deleteMember_withReturnedLoanHistory_returns409() throws Exception {
        Long memberId = saveMember("ali@example.com");
        Long bookId = saveBook("978-1", 1);
        Long loanId = borrow(memberId, bookId);
        mockMvc.perform(post("/api/v1/loans/{id}/return", loanId)).andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/members/{id}", memberId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DELETE_BLOCKED_BY_HISTORY"));

        assertThat(memberRepository.existsById(memberId)).isTrue();
    }

    private Long saveMember(String email) {
        return memberRepository.saveAndFlush(new Member("Ali", "Aliyev", email)).getId();
    }

    private Long saveBook(String isbn, int total) {
        return bookRepository.saveAndFlush(new Book(isbn, "Title", "Author", total)).getId();
    }

    private int available(Long bookId) {
        return bookRepository.findById(bookId).orElseThrow().getAvailableCopies();
    }

    private Long borrow(Long memberId, Long bookId) throws Exception {
        String body = mockMvc.perform(post("/api/v1/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loanJson(memberId, bookId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private Long[] borrowNewBooks(Long memberId, int count) throws Exception {
        Long[] loanIds = new Long[count];
        for (int i = 0; i < count; i++) {
            Long bookId = saveBook("978-B" + i, 2);
            loanIds[i] = borrow(memberId, bookId);
        }
        return loanIds;
    }

    private String loanJson(Long memberId, Long bookId) {
        return """
                {"memberId":%d,"bookId":%d}
                """.formatted(memberId, bookId);
    }
}