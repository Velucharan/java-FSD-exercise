package com.example.approval.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.approval.dto.request.RequestActorDto;
import com.example.approval.dto.request.RequestResponseDto;
import com.example.approval.exception.GlobalExceptionHandler;
import com.example.approval.model.User;
import com.example.approval.model.enums.RequestCategory;
import com.example.approval.model.enums.RequestPriority;
import com.example.approval.model.enums.RequestStatus;
import com.example.approval.model.enums.Role;
import com.example.approval.security.CustomUserDetailsService;
import com.example.approval.security.JwtAuthenticationFilter;
import com.example.approval.security.JwtService;
import com.example.approval.security.SecurityConfig;
import com.example.approval.security.UserPrincipal;
import com.example.approval.service.AuthService;
import com.example.approval.service.RequestService;
import com.example.approval.service.UserService;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest(controllers = {AuthController.class, UserController.class, RequestController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
class SecurityAndWorkflowWebMvcTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private CustomUserDetailsService userDetailsService;
    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private UserService userService;
    @MockitoBean
    private RequestService requestService;

    @Test
    void csrfEndpointIssuesReadableCookieAndToken() throws Exception {
        mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andExpect(cookie().httpOnly("XSRF-TOKEN", false))
                .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void loginSetsHttpOnlyJwtCookieAndHidesTokenFromBody() throws Exception {
        User asha = sampleUser("u1", "Asha Nair", "asha@approvalflow.test", Role.USER);
        when(authService.login(any())).thenReturn(new UserPrincipal(asha));

        Cookie xsrfCookie = fetchXsrfCookie();

        mockMvc.perform(post("/api/auth/login")
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"asha@approvalflow.test\",\"password\":\"Pass@1234\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("accessToken=")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.user.email").value("asha@approvalflow.test"))
                .andExpect(jsonPath("$.data.token").doesNotExist());
    }

    @Test
    void unauthenticatedGetProtectedEndpointReturns401() throws Exception {
        mockMvc.perform(get("/api/requests"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void postWithoutCsrfTokenReturns403EvenWhenAuthenticated() throws Exception {
        User asha = sampleUser("u1", "Asha Nair", "asha@approvalflow.test", Role.USER);
        UserPrincipal principal = new UserPrincipal(asha);
        when(userDetailsService.loadById("u1")).thenReturn(principal);
        String jwt = jwtService.generateToken(principal);

        mockMvc.perform(post("/api/requests")
                        .cookie(new Cookie("accessToken", jwt))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"T\",\"description\":\"D\",\"category\":\"IT\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Invalid or missing CSRF token"));
    }

    @Test
    void nonAdminCallingUsersListReturns403() throws Exception {
        User asha = sampleUser("u1", "Asha Nair", "asha@approvalflow.test", Role.USER);
        UserPrincipal principal = new UserPrincipal(asha);
        when(userDetailsService.loadById("u1")).thenReturn(principal);
        String jwt = jwtService.generateToken(principal);

        mockMvc.perform(get("/api/users")
                        .cookie(new Cookie("accessToken", jwt)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Access denied"));
    }

    @Test
    void authenticatedPostWithValidCsrfCreatesRequest() throws Exception {
        User asha = sampleUser("u1", "Asha Nair", "asha@approvalflow.test", Role.USER);
        UserPrincipal principal = new UserPrincipal(asha);
        when(userDetailsService.loadById("u1")).thenReturn(principal);
        String jwt = jwtService.generateToken(principal);

        RequestResponseDto dto = new RequestResponseDto(
                "req-1", "REQ-2026-12345678", "New laptop", "For dev work",
                RequestCategory.IT, RequestPriority.HIGH, RequestStatus.DRAFT,
                new RequestActorDto("u1", "Asha Nair", null), null, null, null, null, null, null,
                false, null, false, null, List.of(), Instant.now(), Instant.now(), 1L);
        when(requestService.create(any(), any())).thenReturn(dto);

        Cookie xsrfCookie = fetchXsrfCookie();

        mockMvc.perform(post("/api/requests")
                        .cookie(new Cookie("accessToken", jwt), xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"New laptop\",\"description\":\"For dev work\",\"category\":\"IT\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));
    }

    private Cookie fetchXsrfCookie() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        return result.getResponse().getCookie("XSRF-TOKEN");
    }

    private User sampleUser(String id, String name, String email, Role role) {
        User u = new User();
        u.setId(id);
        u.setName(name);
        u.setEmail(email);
        u.setPasswordHash("$2a$10$uY6QjxmZsg17nDJlxwjVquKuSrJ2DoID1B.YQTF6qgF2bGiPh/bXW");
        u.setRole(role);
        u.setActive(true);
        return u;
    }
}
