package com.relieflink.security;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.authentication
    .AuthenticationManager;

import org.springframework.security.config.annotation
    .authentication.configuration.AuthenticationConfiguration;

import org.springframework.security.config.annotation
    .method.configuration.EnableMethodSecurity;

import org.springframework.security.config.annotation
    .web.builders.HttpSecurity;

import org.springframework.security.config.annotation
    .web.configuration.EnableWebSecurity;

import org.springframework.security.config.http
    .SessionCreationPolicy;

import org.springframework.security.crypto.bcrypt
    .BCryptPasswordEncoder;

import org.springframework.security.crypto.password
    .PasswordEncoder;

import org.springframework.security.web.SecurityFilterChain;

import org.springframework.security.web.authentication
    .UsernamePasswordAuthenticationFilter;

import org.springframework.web.cors.*;

import lombok.RequiredArgsConstructor;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtFilter;

    @Bean
    public PasswordEncoder passwordEncoder() {

        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config)
            throws Exception {

        return config.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http
            .csrf(csrf -> csrf.disable())

            .cors(cors -> cors.configurationSource(
                corsConfigurationSource()
            ))

            .sessionManagement(session ->
                session.sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            )

            .authorizeHttpRequests(auth -> auth

                .requestMatchers(
                    "/api/auth/login",
                    "/api/auth/register"
                ).permitAll()

                .requestMatchers(
                    "/api/coordinator/**",
                    "/api/reports/**"
                ).hasRole("COORDINATOR")

                .requestMatchers(
                    "/api/partner/**"
                ).hasRole("PARTNER")

                .requestMatchers(
                    "/api/volunteer/**"
                ).hasRole("VOLUNTEER")

                .anyRequest().authenticated()
            )

            .exceptionHandling(ex -> ex

                .authenticationEntryPoint(
                    (request, response, exception) -> {

                        response.setStatus(401);
                        response.setContentType(
                            "application/json"
                        );

                        response.getWriter().write(
                            "{\"message\":\"Authentication required\"}"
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
                            "{\"message\":\"Access denied\"}"
                        );
                    }
                )
            )
            .addFilterBefore(
                jwtFilter,
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }

    @Bean
    public CorsConfigurationSource
            corsConfigurationSource() {

        CorsConfiguration config =
            new CorsConfiguration();

        config.setAllowedOrigins(
            List.of(
                "http://localhost:3000",
                "http://localhost:5173"
            )
        );

        config.setAllowedMethods(
            List.of(
                "GET", "POST", "PUT",
                "PATCH", "DELETE", "OPTIONS"
            )
        );

        config.setAllowedHeaders(
            List.of("Authorization", "Content-Type")
        );

        UrlBasedCorsConfigurationSource source =
            new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration(
            "/**", config
        );

        return source;
    }
}