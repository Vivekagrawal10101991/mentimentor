package com.mentormarketplace.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mentormarketplace.auth.JwtAuthenticationFilter;
import com.mentormarketplace.auth.JwtTokenService;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

/** No controllers are loaded: a 404 means the request got past security, a 401/403 means it was stopped. */
@SpringJUnitWebConfig(SecurityConfigAccessTest.TestApp.class)
class SecurityConfigAccessTest {

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    @Import({SecurityConfig.class, JwtAuthenticationFilter.class})
    static class TestApp {
        @Bean
        JwtTokenService jwtTokenService() {
            return new JwtTokenService(
                    new JwtProperties("test-secret", "test", Duration.ofMinutes(5), Duration.ofMinutes(5),
                            Duration.ofMinutes(5)));
        }
    }

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtTokenService jwtTokenService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    @ParameterizedTest
    @CsvSource({
            "POST,/booking/create",
            "POST,/booking/start",
            "POST,/booking/end",
            "POST,/mentors/profile",
            "POST,/mentors/availability",
            "GET,/mentors/available",
            "POST,/users/profile",
            "POST,/payment/confirm",
            "GET,/mentors/me/profile",
            "POST,/parent/send-otp",
            "GET,/tutor/access",
            "GET,/quizzes",
            "POST,/quizzes/1/finish",
            "GET,/progress",
            "POST,/parent-access/code",
            "GET,/parent-portal/children",
            "PUT,/class-feedback/1",
            "POST,/tutor/messages",
            "GET,/admin/mentors",
            "GET,/admin/question-bank/questions",
            "POST,/admin/question-bank/materials/start-all",
            "GET,/some-future-endpoint"
    })
    void anonymousCallersAreRejected(String method, String path) throws Exception {
        mvc.perform(request(HttpMethod.valueOf(method), path)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @CsvSource({
            "POST,/auth/otp/send",
            "POST,/auth/parent/otp/verify",
            "GET,/auth/google/calendar/callback",
            "POST,/webhooks/cashfree",
            "GET,/actuator/health",
            "GET,/mentors/search",
            "GET,/mentors/7d0b3c52-6a53-4b0a-9a51-3a6d1f0f3c11",
            "GET,/mentors/7d0b3c52-6a53-4b0a-9a51-3a6d1f0f3c11/bookable-slots",
            "GET,/mentors/7d0b3c52-6a53-4b0a-9a51-3a6d1f0f3c11/intro-video"
    })
    void publicPagesStayOpen(String method, String path) throws Exception {
        mvc.perform(request(HttpMethod.valueOf(method), path)).andExpect(status().isNotFound());
    }

    @Test
    void refreshTokenIsNotALogin() throws Exception {
        String bearer = "Bearer " + jwtTokenService.createRefreshToken(UUID.randomUUID());
        mvc.perform(request(HttpMethod.GET, "/tutor/access").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void parentsReachOnlyTheirPortal() throws Exception {
        String bearer = "Bearer " + jwtTokenService.createAccessToken(UUID.randomUUID(), List.of("parent"));
        mvc.perform(request(HttpMethod.GET, "/parent-portal/children").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNotFound());
        for (String path : List.of("/progress", "/quizzes", "/tutor/messages", "/users/me", "/payments",
                "/parent-access", "/mentors/me/profile", "/admin/mentors", "/some-future-endpoint")) {
            mvc.perform(request(HttpMethod.GET, path).header(HttpHeaders.AUTHORIZATION, bearer))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void signedInUserPassesButCannotReachAdmin() throws Exception {
        String bearer = "Bearer " + jwtTokenService.createAccessToken(UUID.randomUUID(), List.of("mentee"));
        mvc.perform(request(HttpMethod.POST, "/booking/create").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNotFound());
        mvc.perform(request(HttpMethod.GET, "/admin/mentors").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isForbidden());
        mvc.perform(request(HttpMethod.GET, "/parent-portal/children").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isForbidden());
    }
}
