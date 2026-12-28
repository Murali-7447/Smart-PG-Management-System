package com.pgmanagement.smartpg.service;

import com.pgmanagement.smartpg.dto.auth.AuthResponse;
import com.pgmanagement.smartpg.dto.auth.LoginRequest;
import com.pgmanagement.smartpg.dto.auth.RegisterRequest;

public interface AuthService {
    AuthResponse register(RegisterRequest request);
    AuthResponse login(LoginRequest request);
    AuthResponse getCurrentUser(String email);
}
