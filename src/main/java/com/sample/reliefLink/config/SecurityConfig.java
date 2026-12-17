package com.sample.reliefLink.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http
            .csrf(csrf -> csrf.ignoringRequestMatchers(
                "/api/partners",
                "/api/partners/*/verification",
                "/api/offers",
                "/api/offers/**"
            ))

            .authorizeHttpRequests(auth -> auth

                // Partner registration

                .requestMatchers(
                    HttpMethod.POST,
                    "/api/partners"
                ).permitAll()

                // Partner verification

                .requestMatchers(
                    HttpMethod.PATCH,
                    "/api/partners/*/verification"
                ).hasRole("REVIEWER")

                // Partner dashboard - NEW

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/partners/me/dashboard"
                ).hasRole("PARTNER")

                // Resource management

                .requestMatchers(
                    "/api/offers",
                    "/api/offers/**"
                ).hasRole("PARTNER")

                .anyRequest().authenticated()
            )

            .httpBasic(Customizer.withDefaults());

        return http.build();
    }

    @Bean
    public UserDetailsService userDetailsService(

            @Value("${REVIEWER_PASSWORD}")
            String reviewerPassword,

            @Value("${PARTNER_PASSWORD}")
            String partnerPassword) {

        return new InMemoryUserDetailsManager(

            User.withUsername("reviewer")
                .password("{noop}" + reviewerPassword)
                .roles("REVIEWER")
                .build(),

            User.withUsername("partner1")
                .password("{noop}" + partnerPassword)
                .roles("PARTNER")
                .build()
        );
    }
}