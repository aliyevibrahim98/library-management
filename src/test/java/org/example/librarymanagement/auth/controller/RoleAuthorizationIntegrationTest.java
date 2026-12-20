package org.example.librarymanagement.auth.controller;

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
import org.example.librarymanagement.member.repository.MemberRepository;
import org.example.librarymanagement.user.entity.User;
import org.example.librarymanagement.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class RoleAuthorizationIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "password123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private LoanRepository loanRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    @AfterEach
    void cleanDatabase() {
        userRepository.deleteAll();
        loanRepository.deleteAll();
        memberRepository.deleteAll();
        bookRepository.deleteAll();
    }

    @Test
    void user_cannotCreateUpdateOrDeleteBooks_butCanReadThem() throws Exception {
        String userToken = registerAndLogin("ali@example.com").token();
        Long bookId = saveBook("978-1", 2);

        mockMvc.perform(post("/api/v1/books")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isbn\":\"978-2\",\"title\":\"T\",\"author\":\"A\",\"totalCopies\":1}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(delete("/api/v1/books/" + bookId).header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/books").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk());
    }

    @Test
    void admin_canCreateBooks() throws Exception {
        String adminToken = createAdminAndLogin("admin@example.com");

        mockMvc.perform(post("/api/v1/books")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isbn\":\"978-2\",\"title\":\"T\",\"author\":\"A\",\"totalCopies\":1}"))
                .andExpect(status().isCreated());
    }

    @Test
    void user_cannotAccessMembersApi() throws Exception {
        String userToken = registerAndLogin("ali@example.com").token();

        mockMvc.perform(get("/api/v1/members").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void user_canBorrowForSelf_butNotForAnotherMember() throws Exception {
        Session ali = registerAndLogin("ali@example.com");
        Session vali = registerAndLogin("vali@example.com");
        Long bookId = saveBook("978-1", 5);

        mockMvc.perform(post("/api/v1/loans")
                        .header("Authorization", "Bearer " + ali.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loanJson(ali.memberId(), bookId)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/loans")
                        .header("Authorization", "Bearer " + ali.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loanJson(vali.memberId(), bookId)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void user_seesOnlyOwnLoans_andCannotFilterByAnotherMember() throws Exception {
        Session ali = registerAndLogin("ali@example.com");
        Session vali = registerAndLogin("vali@example.com");
        Long bookId = saveBook("978-1", 5);
        borrow(ali, bookId);
        borrow(vali, bookId);

        mockMvc.perform(get("/api/v1/loans").header("Authorization", "Bearer " + ali.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].memberId").value(ali.memberId()));

        mockMvc.perform(get("/api/v1/loans")
                        .param("memberId", String.valueOf(vali.memberId()))
                        .header("Authorization", "Bearer " + ali.token()))
                .andExpect(status().isForbidden());
    }

    @Test
    void admin_seesAllLoans() throws Exception {
        Session ali = registerAndLogin("ali@example.com");
        Session vali = registerAndLogin("vali@example.com");
        Long bookId = saveBook("978-1", 5);
        borrow(ali, bookId);
        borrow(vali, bookId);
        String adminToken = createAdminAndLogin("admin@example.com");

        mockMvc.perform(get("/api/v1/loans").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void user_canReturnOwnLoan_butNotAnothersLoan() throws Exception {
        Session ali = registerAndLogin("ali@example.com");
        Session vali = registerAndLogin("vali@example.com");
        Long bookId = saveBook("978-1", 5);
        Long aliLoan = borrow(ali, bookId);

        mockMvc.perform(post("/api/v1/loans/" + aliLoan + "/return")
                        .header("Authorization", "Bearer " + vali.token()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/loans/" + aliLoan)
                        .header("Authorization", "Bearer " + vali.token()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/loans/" + aliLoan + "/return")
                        .header("Authorization", "Bearer " + ali.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETURNED"));
    }

    private record Session(String token, Long memberId) {
    }

    private Session registerAndLogin(String email) throws Exception {
        String registered = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Ali","lastName":"Aliyev","email":"%s","password":"%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long memberId = ((Number) JsonPath.read(registered, "$.memberId")).longValue();
        return new Session(login(email), memberId);
    }

    private String createAdminAndLogin(String email) throws Exception {
        userRepository.saveAndFlush(User.createAdmin(email, passwordEncoder.encode(PASSWORD)));
        return login(email);
    }

    private String login(String email) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private Long saveBook(String isbn, int total) {
        return bookRepository.saveAndFlush(new Book(isbn, "Title", "Author", total)).getId();
    }

    private Long borrow(Session session, Long bookId) throws Exception {
        String body = mockMvc.perform(post("/api/v1/loans")
                        .header("Authorization", "Bearer " + session.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loanJson(session.memberId(), bookId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private String loanJson(Long memberId, Long bookId) {
        return """
                {"memberId":%d,"bookId":%d}
                """.formatted(memberId, bookId);
    }
}
