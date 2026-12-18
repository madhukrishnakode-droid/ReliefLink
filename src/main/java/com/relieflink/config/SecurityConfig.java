package com.relieflink.config;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.http.HttpMethod;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.relieflink.security.CustomUserDetailsService;
import com.relieflink.security.JwtAuthenticationFilter;

import lombok.RequiredArgsConstructor;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtFilter;

    private final CustomUserDetailsService
            userDetailsService;

    // Password hashing
    @Bean
    public PasswordEncoder passwordEncoder() {

        return new BCryptPasswordEncoder();
    }

    // Database authentication
    @Bean
    public DaoAuthenticationProvider
            authenticationProvider() {

        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(
                    userDetailsService
                );

        provider.setPasswordEncoder(passwordEncoder());

        return provider;
    }

    // Authentication manager
    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration configuration)
            throws Exception {

        return configuration.getAuthenticationManager();
    }

    // Prevent duplicate servlet filter registration
    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter>
            jwtFilterRegistration() {

        FilterRegistrationBean<JwtAuthenticationFilter>
                registration =
                    new FilterRegistrationBean<>(jwtFilter);

        registration.setEnabled(false);

        return registration;
    }

    // API security configuration
    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http

            .csrf(AbstractHttpConfigurer::disable)

            .formLogin(AbstractHttpConfigurer::disable)

            .httpBasic(AbstractHttpConfigurer::disable)

            .sessionManagement(session ->
                session.sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            )

            .authorizeHttpRequests(auth -> auth

                // Public login API
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/login"
                ).permitAll()

                // Volunteer profile
                .requestMatchers(
                    "/api/volunteers/me",
                    "/api/volunteers/me/**"
                ).hasRole("VOLUNTEER")

                // Coordinator views volunteers
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/volunteers"
                ).hasRole("COORDINATOR")

                // Manual task assignment
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/dispatches"
                ).hasRole("COORDINATOR")

                // Volunteer views tasks
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/dispatches/my-tasks"
                ).hasRole("VOLUNTEER")

                // Coordinator views tasks
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/dispatches/coordinator"
                ).hasRole("COORDINATOR")

                // Volunteer manually updates status
                .requestMatchers(
                    HttpMethod.PATCH,
                    "/api/dispatches/*/status"
                ).hasRole("VOLUNTEER")

                // Coordinator manually reassigns task
                .requestMatchers(
                    HttpMethod.PATCH,
                    "/api/dispatches/*/reassign"
                ).hasRole("COORDINATOR")

                // Coordinator verifies delivery
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/dispatches/*/confirm-delivery"
                ).hasRole("COORDINATOR")

                // Task details and history
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/dispatches/*",
                    "/api/dispatches/*/history"
                ).hasAnyRole(
                    "VOLUNTEER",
                    "COORDINATOR"
                )

                .anyRequest().denyAll()
            )

            .exceptionHandling(ex -> ex

                .authenticationEntryPoint(
                    (request, response, exception) -> {

                        response.setStatus(401);

                        response.setContentType(
                            "application/json"
                        );

                        response.getWriter().write(
                            "{\"status\":401,"
                            + "\"message\":"
                            + "\"Authentication required\"}"
                        );
                    }
                )

                .accessDeniedHandler(
                    (request, response, exception) -> {

                        response.setStatus(403);

                        response.setContentType(
                            "application/json"
                        );

                        response.getWriter().write(
                            "{\"status\":403,"
                            + "\"message\":"
                            + "\"Access denied\"}"
                        );
                    }
                )
            )

            .authenticationProvider(
                authenticationProvider()
            )

            .addFilterBefore(
                jwtFilter,
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }
}