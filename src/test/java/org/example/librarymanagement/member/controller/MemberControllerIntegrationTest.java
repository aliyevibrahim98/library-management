package org.example.librarymanagement.member.controller;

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
import org.example.librarymanagement.common.exception.DuplicateResourceException;
import org.example.librarymanagement.member.dto.CreateMemberRequest;
import org.example.librarymanagement.member.entity.Member;
import org.example.librarymanagement.member.repository.MemberRepository;
import org.example.librarymanagement.member.service.MemberService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import org.example.librarymanagement.loan.repository.LoanRepository;


@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
class MemberControllerIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private MemberService memberService;

    @Autowired
    private LoanRepository loanRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void cleanDatabase() {
        loanRepository.deleteAll();
        memberRepository.deleteAll();
    }

    @Test
    void create_returns201_andMemberCanBeFetched() throws Exception {
        String body = mockMvc.perform(post("/api/v1/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberJson("Ibrahim", "Aliyev", "Aliyev@example.com")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.firstName").value("Ibrahim"))
                .andExpect(jsonPath("$.email").value("Aliyev@example.com"))
                .andReturn().getResponse().getContentAsString();

        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        mockMvc.perform(get("/api/v1/members/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastName").value("Aliyev"));

        String body2 = mockMvc.perform(post("/api/v1/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberJson("Kamil", "Asgerov", "Asgerov@example.com")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.firstName").value("Kamil"))
                .andExpect(jsonPath("$.email").value("Asgerov@example.com"))
                .andReturn().getResponse().getContentAsString();

        long id2 = ((Number) JsonPath.read(body2, "$.id")).longValue();

        mockMvc.perform(get("/api/v1/members/{id}", id2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastName").value("Asgerov"));
    }

    @Test
    void getById_notFound_returns404() throws Exception {
        mockMvc.perform(get("/api/v1/members/{id}", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Member not found: 999999"));
    }

    @Test
    void getAll_isPaged_andSizeIsCappedAtMax() throws Exception {
        saveMember("a@example.com");
        saveMember("b@example.com");
        saveMember("c@example.com");

        mockMvc.perform(get("/api/v1/members").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(3));

        mockMvc.perform(get("/api/v1/members").param("size", "1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void update_changesAllFields() throws Exception {
        Long id = saveMember("Aliyev@example.com");

        mockMvc.perform(put("/api/v1/members/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberJson("Kamil", "Asgerov", "Asgerov@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Kamil"))
                .andExpect(jsonPath("$.lastName").value("Asgerov"))
                .andExpect(jsonPath("$.email").value("Asgerov@example.com"));
    }

    @Test
    void update_sameMemberChangingOnlyEmailCase_isAllowed() throws Exception {
        Long id = saveMember("Aliyev@example.com");

        mockMvc.perform(put("/api/v1/members/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberJson("Ibrahim", "Aliyev", "ALIYEV@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ALIYEV@example.com"));
    }

    @Test
    void delete_returns204_thenMemberIsGone() throws Exception {
        Long id = saveMember("Aliyev@example.com");

        mockMvc.perform(delete("/api/v1/members/{id}", id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/members/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_duplicateEmailWithDifferentCase_returns409() throws Exception {
        saveMember("Aliyev@example.com");

        mockMvc.perform(post("/api/v1/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberJson("Other", "Person", "ALIYEV@Example.COM")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL"))
                .andExpect(jsonPath("$.message").value("A member with email ALIYEV@Example.COM already exists"));
    }

    @Test
    void update_emailTakenByAnotherMemberInDifferentCase_returns409() throws Exception {
        saveMember("Aliyev@example.com");
        Long second = saveMember("Asgerov@example.com");

        mockMvc.perform(put("/api/v1/members/{id}", second)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberJson("Kamil", "Asgerov", "Aliyev@example.com")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL"));
    }

    @Test
    void database_uniqueIndexOnLowerEmail_rejectsCaseVariant() {
        saveMember("Aliyev@example.com");

        assertThatThrownBy(() -> memberRepository.saveAndFlush(
                new Member("Other", "Person", "ALIYEV@EXAMPLE.COM")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @CsvSource({
            "en, First name is required",
            "az, Ad məcburidir",
            "ru, Имя обязательно"
    })
    void create_blankFirstName_returns400WithLocalizedFieldError(String lang, String expectedMessage)
            throws Exception {
        mockMvc.perform(post("/api/v1/members")
                        .header("Accept-Language", lang)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberJson("", "Aliyev", "Aliyev@example.com")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(1))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("firstName"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value(expectedMessage));
    }

    @Test
    void create_invalidEmailFormat_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(memberJson("Ibrahim", "Aliyev", "not-an-email")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(1))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("email"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("Email format is invalid"));
    }

    @Test
    void findByIdForUpdate_usesForNoKeyUpdate_notForUpdate() {
        Long id = saveMember("Aliyev@example.com");

        transactionTemplate.executeWithoutResult(tx -> {
            memberRepository.findByIdForUpdate(id).orElseThrow();

            assertThatCode(() -> runOnSeparateConnection(
                    "select id from members where id = ? for key share nowait", id))
                    .doesNotThrowAnyException();

            assertThatThrownBy(() -> runOnSeparateConnection(
                    "select id from members where id = ? for no key update nowait", id))
                    .isInstanceOf(SQLException.class)
                    .extracting(ex -> ((SQLException) ex).getSQLState())
                    .isEqualTo("55P03");
        });
    }

    @Test
    void parallelCreateWithSameEmailInDifferentCases_onlyOneSucceeds() throws Exception {
        int threads = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            String email = (i % 2 == 0) ? "race@example.com" : "RACE@Example.com";
            CreateMemberRequest request = new CreateMemberRequest("Race", "Member", email);
            futures.add(executor.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    memberService.create(request);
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
        assertThat(memberRepository.count()).isEqualTo(1);
    }

    private Long saveMember(String email) {
        return memberRepository.saveAndFlush(new Member("Ibrahim", "Aliyev", email)).getId();
    }

    private void runOnSeparateConnection(String sql, Long id) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.execute();
        }
    }

    private String memberJson(String firstName, String lastName, String email) {
        return """
                {"firstName":"%s","lastName":"%s","email":"%s"}
                """.formatted(firstName, lastName, email);
    }
}