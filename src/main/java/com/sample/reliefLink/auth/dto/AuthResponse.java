package com.sample.reliefLink.auth.dto;

import com.sample.reliefLink.auth.Role;
import lombok.Getter;

@Getter
public class AuthResponse {
    private String accessToken;
    private String tokenType = "Bearer";
    private String name;
    private String email;
    private Role role;
    private Long partnerId;

    public AuthResponse(
            String accessToken,
            String name,
            String email,
            Role role,
            Long partnerId) {
        this.accessToken = accessToken;
        this.name = name;
        this.email = email;
        this.role = role;
        this.partnerId = partnerId;
    }
}
