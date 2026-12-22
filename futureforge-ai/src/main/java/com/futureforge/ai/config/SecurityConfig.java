package com.futureforge.ai.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.futureforge.ai.dto.response.ApiResponse;
import com.futureforge.ai.security.oauth2.CustomOAuth2UserService;
import com.futureforge.ai.security.oauth2.HttpCookieOAuth2AuthorizationRequestRepository;
import com.futureforge.ai.security.oauth2.OAuth2AuthenticationFailureHandler;
import com.futureforge.ai.security.oauth2.OAuth2AuthenticationSuccessHandler;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthFilter;
    private final RateLimitFilter rateLimitFilter;
    private final AuthenticationProvider authenticationProvider;
    private final CustomOAuth2UserService customOAuth2UserService;
    private final OAuth2AuthenticationSuccessHandler oAuth2AuthenticationSuccessHandler;
    private final OAuth2AuthenticationFailureHandler oAuth2AuthenticationFailureHandler;
    private final HttpCookieOAuth2AuthorizationRequestRepository httpCookieOAuth2AuthorizationRequestRepository;
    private final ObjectMapper objectMapper;

    @Value("${springdoc.api-docs.enabled:true}")
    private boolean apiDocsEnabled;

    @Value("${springdoc.swagger-ui.enabled:true}")
    private boolean swaggerUiEnabled;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .headers(headers -> headers
                        .contentTypeOptions(Customizer.withDefaults())
                        .frameOptions(frame -> frame.deny())
                        .referrerPolicy(referrer -> referrer
                                .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)
                        )
                        .httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31536000)
                        )
                )
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers("/api/auth/me", "/api/auth/logout").authenticated();
                    auth.requestMatchers(
                            "/",
                            "/health",
                            "/api/health",
                            "/api/auth/send-otp",
                            "/api/auth/verify-otp",
                            "/api/auth/login",
                            "/api/auth/refresh",
                            "/api/auth/forgot-password",
                            "/api/auth/reset-password",
                            "/api/public/certificates/**",
                            "/oauth2/**",
                            "/login/oauth2/**"
                    ).permitAll();
                    if (swaggerUiEnabled) {
                        auth.requestMatchers("/swagger-ui/**", "/swagger-ui.html").permitAll();
                    }
                    if (apiDocsEnabled) {
                        auth.requestMatchers("/api-docs/**", "/v3/api-docs/**").permitAll();
                    }
                    // Strict portal data isolation via RBAC
                    auth.requestMatchers("/api/recruiter/**").hasRole("RECRUITER");
                    auth.requestMatchers(
                            "/api/profile/**",
                            "/api/domains/**",
                            "/api/career/**",
                            "/api/assessment/**",
                            "/api/roadmaps/**",
                            "/api/chat/**",
                            "/api/export/**",
                            "/api/journey/**"
                    ).hasAnyRole("USER", "ADMIN");
                    auth.anyRequest().authenticated();
                })
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            Object attr = request.getAttribute(JwtAuthenticationFilter.AUTH_ERROR_ATTR);
                            String message = (attr instanceof String s && !s.isBlank())
                                    ? s
                                    : "Authentication required";
                            objectMapper.writeValue(response.getWriter(), ApiResponse.error(message));
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            objectMapper.writeValue(response.getWriter(), ApiResponse.error("Access denied"));
                        })
                )
                .oauth2Login(oauth2 -> oauth2
                        .authorizationEndpoint(authorization -> authorization
                                .baseUri("/oauth2/authorization")
                                .authorizationRequestRepository(httpCookieOAuth2AuthorizationRequestRepository)
                        )
                        .userInfoEndpoint(userInfo -> userInfo
                                .userService(customOAuth2UserService)
                        )
                        .successHandler(oAuth2AuthenticationSuccessHandler)
                        .failureHandler(oAuth2AuthenticationFailureHandler)
                )
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .authenticationProvider(authenticationProvider)
                .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
