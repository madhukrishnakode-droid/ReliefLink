package com.relieflink.services;

import java.util.Locale;
import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatus;

import org.springframework.security.authentication
    .AuthenticationManager;

import org.springframework.security.authentication
    .UsernamePasswordAuthenticationToken;

import org.springframework.security.core.userdetails
    .UserDetails;

import org.springframework.security.crypto.password
    .PasswordEncoder;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.relieflink.dto.*;
import com.relieflink.models.User;
import com.relieflink.repos.UserRepo;
import com.relieflink.security.*;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepo userRepo;

    private final PasswordEncoder passwordEncoder;

    private final AuthenticationManager
        authenticationManager;

    private final CustomUserDetailsService
        userDetailsService;

    private final JwtService jwtService;

    @Transactional
    public AuthResponse register(
            RegisterRequest request) {

        String email = request.getEmail()
            .trim()
            .toLowerCase(Locale.ROOT);

        if (userRepo.existsByEmail(email)) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Email already registered"
            );
        }

        if (!"PARTNER".equals(request.getRole()) &&
            !"VOLUNTEER".equals(request.getRole())) {

            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Registration role not allowed"
            );
        }

        if (request.getPassword()
                .getBytes(StandardCharsets.UTF_8)
                .length > 72) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Password exceeds BCrypt limit"
            );
        }

        User user = new User();

        user.setName(request.getName());
        user.setEmail(email);

        user.setPasswordHash(
            passwordEncoder.encode(
                request.getPassword()
            )
        );

        user.setRole(request.getRole());

        userRepo.save(user);

        UserDetails userDetails =
            userDetailsService.loadUserByUsername(
                user.getEmail()
            );

        String token =
            jwtService.generateToken(userDetails);

        return new AuthResponse(
            token,
            user.getId(),
            user.getName(),
            user.getEmail(),
            user.getRole()
        );
    }

    public AuthResponse login(LoginRequest request) {

        String email = request.getEmail()
            .trim()
            .toLowerCase(Locale.ROOT);

        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(
                email,
                request.getPassword()
            )
        );

        User user = userRepo.findByEmail(email)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid credentials"
                )
            );

        UserDetails userDetails =
            userDetailsService.loadUserByUsername(email);

        String token =
            jwtService.generateToken(userDetails);

        return new AuthResponse(
            token,
            user.getId(),
            user.getName(),
            user.getEmail(),
            user.getRole()
        );
    }
}