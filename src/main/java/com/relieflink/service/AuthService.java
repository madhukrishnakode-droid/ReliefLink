package com.relieflink.service;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.relieflink.dto.LoginRequest;
import com.relieflink.dto.LoginResponse;

import com.relieflink.entity.User;
import com.relieflink.exception.ResourceNotFoundException;
import com.relieflink.repository.UserRepository;
import com.relieflink.security.JwtService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private final AuthenticationManager
            authenticationManager;

    private final UserRepository userRepository;

    private final JwtService jwtService;

    public LoginResponse login(LoginRequest request) {

        Authentication authentication =
                authenticationManager.authenticate(

                    new UsernamePasswordAuthenticationToken(
                        request.email(),
                        request.password()
                    )
                );

        UserDetails userDetails =
                (UserDetails) authentication.getPrincipal();

        User user = userRepository
                .findByEmail(userDetails.getUsername())
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        "User not found"
                    )
                );

        String token =
                jwtService.generateToken(userDetails);

        return new LoginResponse(
            token,
            "Bearer",
            user.getId(),
            user.getName(),
            user.getEmail(),
            user.getRole()
        );
    }
}