package com.relieflink.dto;

import com.relieflink.enums.Role;

public record LoginResponse(

    String token,

    String tokenType,

    Long userId,

    String name,

    String email,

    Role role

) {
}