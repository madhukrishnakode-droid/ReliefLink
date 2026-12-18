package com.sample.reliefLink.auth;

import com.sample.reliefLink.auth.dto.AuthResponse;
import com.sample.reliefLink.auth.dto.LoginRequest;
import com.sample.reliefLink.partner.dto.PartnerRequestDTO;
import com.sample.reliefLink.partner.dto.PartnerResponseDTO;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final PartnerIdentityResolver identityResolver;

    public AuthController(
            AuthService authService,
            PartnerIdentityResolver identityResolver) {
        this.authService = authService;
        this.identityResolver = identityResolver;
    }

    @PostMapping("/register")
    public ResponseEntity<PartnerResponseDTO> register(
            @Valid @RequestBody PartnerRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(authService.registerPartner(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @GetMapping("/me")
    public ResponseEntity<AuthResponse> me(Principal principal) {
        return ResponseEntity.ok(authService.me(
                identityResolver.requireUser(principal)));
    }
}
