package com.relieflink.services;

import com.relieflink.dto.AuthResponse;
import com.relieflink.dto.CoordinatorResubmitRequest;
import com.relieflink.dto.LoginRequest;
import com.relieflink.dto.RegisterRequest;
import com.relieflink.dto.UserProfileDTO;

public interface AuthService {

	UserProfileDTO register(RegisterRequest request);

	AuthResponse login(LoginRequest request);

	UserProfileDTO getCurrentUser(String email);

	UserProfileDTO resubmitCoordinatorRegistration(String email, CoordinatorResubmitRequest request);
}
