package org.example.librarymanagement.book.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.sql.DataSource;

import org.example.librarymanagement.AbstractIntegrationTest;
import org.example.librarymanagement.book.dto.CreateBookRequest;
import org.example.librarymanagement.book.entity.Book;
import org.example.librarymanagement.book.repository.BookRepository;
import org.example.librarymanagement.book.service.BookService;
import org.example.librarymanagement.common.exception.DuplicateResourceException;
import org.example.librarymanagement.member.entity.Member;
import org.example.librarymanagement.member.repository.MemberRepository;
import org.example.librarymanagement.loan.entity.Loan;
import org.example.librarymanagement.loan.repository.LoanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.Instant;

@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
class BookControllerIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private LoanRepository loanRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private BookService bookService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void cleanDatabase() {
        loanRepository.deleteAll();
        memberRepository.deleteAll();
        bookRepository.deleteAll();
    }

    @Test
    void create_returns201_availableEqualsTotal_andBookCanBeFetched() throws Exception {
        String body = mockMvc.perform(post("/api/v1/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("978-1", "Clean Code", "Robert Martin", 5)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isbn").value("978-1"))
                .andExpect(jsonPath("$.totalCopies").value(5))
                .andExpect(jsonPath("$.availableCopies").value(5))
                .andReturn().getResponse().getContentAsString();

        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        mockMvc.perform(get("/api/v1/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Clean Code"))
                .andExpect(jsonPath("$.author").value("Robert Martin"));
    }

    @Test
    void getById_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/v1/books/{id}", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Book not found: 999999"));
    }

    @Test
    void getAll_isPaged_andSizeIsCappedAtMax() throws Exception {
        saveBook("978-1", 1);
        saveBook("978-2", 1);
        saveBook("978-3", 1);

        mockMvc.perform(get("/api/v1/books").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(3));

        mockMvc.perform(get("/api/v1/books").param("size", "1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void update_changesFields_andRecalculatesAvailable() throws Exception {
        Long id = saveBookWithActiveLoans("978-1", 5, 3);

        mockMvc.perform(put("/api/v1/books/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("978-NEW", "New Title", "New Author", 10)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isbn").value("978-NEW"))
                .andExpect(jsonPath("$.title").value("New Title"))
                .andExpect(jsonPath("$.totalCopies").value(10))
                .andExpect(jsonPath("$.availableCopies").value(7));
    }

    @Test
    void delete_returns204_thenBookIsGone() throws Exception {
        Long id = saveBook("978-1", 1);

        mockMvc.perform(delete("/api/v1/books/{id}", id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/books/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_duplicateIsbn_returns409() throws Exception {
        saveBook("978-1", 1);

        mockMvc.perform(post("/api/v1/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("978-1", "Other", "Other", 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_ISBN"))
                .andExpect(jsonPath("$.message").value("A book with ISBN 978-1 already exists"));
    }

    @Test
    void update_isbnTakenByAnotherBook_returns409() throws Exception {
        saveBook("978-1", 1);
        Long second = saveBook("978-2", 1);

        mockMvc.perform(put("/api/v1/books/{id}", second)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("978-1", "Title", "Author", 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_ISBN"));
    }

    @Test
    void update_totalBelowActiveLoans_returns409InAzerbaijani() throws Exception {
        Long id = saveBookWithActiveLoans("978-1", 5, 3);

        mockMvc.perform(put("/api/v1/books/{id}", id)
                        .header("Accept-Language", "az")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("978-1", "Title", "Author", 2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_TOTAL_COPIES"))
                .andExpect(jsonPath("$.message")
                        .value("Ümumi nüsxə sayı aktiv icarələrin sayından (3) az ola bilməz"));
    }

    @ParameterizedTest
    @CsvSource({
            "en, Title is required",
            "az, Başlıq məcburidir",
            "ru, Название обязательно"
    })
    void create_blankTitle_returns400WithLocalizedFieldError(String lang, String expectedMessage) throws Exception {
        mockMvc.perform(post("/api/v1/books")
                        .header("Accept-Language", lang)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson("978-1", "", "Robert Martin", 5)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(1))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("title"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value(expectedMessage));
    }

    @Test
    void findByIdForUpdate_usesForNoKeyUpdate_notForUpdate() {
        Long id = saveBook("978-1", 1);

        transactionTemplate.executeWithoutResult(tx -> {
            bookRepository.findByIdForUpdate(id).orElseThrow();

            assertThatCode(() -> runOnSeparateConnection(
                    "select id from books where id = ? for key share nowait", id))
                    .doesNotThrowAnyException();

            assertThatThrownBy(() -> runOnSeparateConnection(
                    "select id from books where id = ? for no key update nowait", id))
                    .isInstanceOf(SQLException.class)
                    .extracting(ex -> ((SQLException) ex).getSQLState())
                    .isEqualTo("55P03");
        });
    }

    @Test
    void lockTimeout_isAppliedToConnections() {
        Long id = saveBook("978-1", 1);

        transactionTemplate.executeWithoutResult(tx -> {
            bookRepository.findByIdForUpdate(id).orElseThrow();

            long startedAt = System.nanoTime();
            assertThatThrownBy(() -> runOnSeparateConnection(
                    "select id from books where id = ? for update", id))
                    .isInstanceOf(SQLException.class)
                    .extracting(ex -> ((SQLException) ex).getSQLState())
                    .isEqualTo("55P03");
            long waitedMillis = (System.nanoTime() - startedAt) / 1_000_000;

            assertThat(waitedMillis).isBetween(4_000L, 15_000L);
        });
    }

    @Test
    void parallelCreateWithSameIsbn_onlyOneSucceeds_othersGetDuplicate() throws Exception {
        int threads = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        CreateBookRequest request = new CreateBookRequest("978-RACE", "Race", "Author", 1);

        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(executor.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    bookService.create(request);
                    return true;
                } catch (DuplicateResourceException ex) {
                    return false;
                }
            }));
        }
        ready.await();
        start.countDown();

        int successes = 0;
        for (Future<Boolean> future : futures) {
            if (future.get()) {
                successes++;
            }
        }
        executor.shutdown();

        assertThat(successes).isEqualTo(1);
        assertThat(bookRepository.count()).isEqualTo(1);
    }

    private Long saveBook(String isbn, int total) {
        return bookRepository.saveAndFlush(new Book(isbn, "Title", "Author", total)).getId();
    }

    private Long saveBookWithActiveLoans(String isbn, int total, int activeLoans) {
        Book book = new Book(isbn, "Title", "Author", total);
        for (int i = 0; i < activeLoans; i++) {
            book.decrementAvailable();
        }
        Book saved = bookRepository.saveAndFlush(book);
        for (int i = 0; i < activeLoans; i++) {
            Member member = memberRepository.saveAndFlush(
                    new Member("Member" + i, "Test", isbn + "-" + i + "@example.com"));
            loanRepository.saveAndFlush(new Loan(member, saved, Instant.now()));
        }
        return saved.getId();
    }

    private void runOnSeparateConnection(String sql, Long id) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.execute();
        }
    }

    private String bookJson(String isbn, String title, String author, int total) {
        return """
                {"isbn":"%s","title":"%s","author":"%s","totalCopies":%d}
                """.formatted(isbn, title, author, total);
    }
}