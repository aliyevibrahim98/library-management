package org.example.librarymanagement.web.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.example.librarymanagement.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/** Thymeleaf səhifələrinin render olunduğunu və giriş qaydalarını yoxlayan "smoke" testlər. */
@AutoConfigureMockMvc
class WebPagesIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void loginAndRegisterPages_arePublic() throws Exception {
        mockMvc.perform(get("/login")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Daxil ol")));
        mockMvc.perform(get("/register")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Qeydiyyat")));
    }

    @Test
    void protectedPage_withoutLogin_redirectsToLogin() throws Exception {
        mockMvc.perform(get("/books"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void postWithoutCsrfToken_isRejected() throws Exception {
        mockMvc.perform(post("/login").param("email", "a@b.az").param("password", "x"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminPages_render() throws Exception {
        mockMvc.perform(get("/books")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/books")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/books/new")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/members")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/loans")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "USER")
    void userCannotOpenAdminPages() throws Exception {
        mockMvc.perform(get("/admin/books")).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/loans")).andExpect(status().isForbidden());
    }
}
