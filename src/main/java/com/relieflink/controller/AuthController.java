package com.relieflink.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.relieflink.dto.LoginRequest;
import com.relieflink.dto.LoginResponse;
import com.relieflink.service.AuthService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(

            @Valid
            @RequestBody
            LoginRequest request) {

        return ResponseEntity.ok(
            authService.login(request)
        );
    }
}