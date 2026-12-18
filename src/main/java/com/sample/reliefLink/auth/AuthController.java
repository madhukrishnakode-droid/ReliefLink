package com.sample.reliefLink.auth;

import com.sample.reliefLink.auth.dto.AuthResponse;
import com.sample.reliefLink.auth.dto.LoginRequest;
import com.sample.reliefLink.partner.dto.PartnerRequestDTO;
import com.sample.reliefLink.partner.dto.PartnerResponseDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Partner registration, JWT login, and current account introspection")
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
    @Operation(summary = "Register a new partner organization and user account")
    public ResponseEntity<PartnerResponseDTO> register(
            @Valid @RequestBody PartnerRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(authService.registerPartner(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate with email and password to receive a JWT access token")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @GetMapping("/me")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Get current authenticated user metadata")
    public ResponseEntity<AuthResponse> me(Principal principal) {
        return ResponseEntity.ok(authService.me(
                identityResolver.requireUser(principal)));
    }
}
