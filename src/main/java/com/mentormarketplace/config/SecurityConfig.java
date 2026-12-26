package com.mentormarketplace.config;

import com.mentormarketplace.auth.JwtAuthenticationFilter;
import com.mentormarketplace.parentaccess.ParentAccount;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthenticatedAuthorizationManager;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

@Configuration
public class SecurityConfig {

    /** Signed in, but not as a parent: parents only get /parent-portal and the public pages. */
    private static final AuthorizationManager<RequestAuthorizationContext> MEMBER = AuthorizationManagers.allOf(
            AuthenticatedAuthorizationManager.authenticated(),
            AuthorizationManagers.not(AuthorityAuthorizationManager.hasRole(ParentAccount.ROLE)));

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationFilter jwtAuthenticationFilter)
            throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/admin/admins").hasRole("super_admin")
                        .requestMatchers(HttpMethod.POST, "/admin/admins").hasRole("super_admin")
                        .requestMatchers("/admin/**").hasAnyRole("admin", "super_admin")
                        .requestMatchers("/auth/**", "/error").permitAll()
                        .requestMatchers("/parent-portal/**").hasRole(ParentAccount.ROLE)
                        .requestMatchers(HttpMethod.POST, "/webhooks/cashfree").permitAll()
                        .requestMatchers("/mentors/me/**", "/mentors/available").access(MEMBER)
                        // Public mentor search, profiles and media.
                        .requestMatchers(HttpMethod.GET, "/mentors/**").permitAll()
                        // Anything not listed above needs a signed-in user, including future endpoints.
                        .anyRequest().access(MEMBER))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> {
                    res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    res.setContentType("application/json");
                    res.getWriter().write(
                            "{\"error\":{\"code\":\"UNAUTHORIZED\",\"message\":\"Authentication required\"}}");
                }))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
