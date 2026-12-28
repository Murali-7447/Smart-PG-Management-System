package com.pgmanagement.smartpg.service.impl;

import com.pgmanagement.smartpg.dto.auth.AuthResponse;
import com.pgmanagement.smartpg.dto.auth.LoginRequest;
import com.pgmanagement.smartpg.dto.auth.RegisterRequest;
import com.pgmanagement.smartpg.entity.Role;
import com.pgmanagement.smartpg.entity.User;
import com.pgmanagement.smartpg.exception.BadRequestException;
import com.pgmanagement.smartpg.exception.ResourceNotFoundException;
import com.pgmanagement.smartpg.repository.UserRepository;
import com.pgmanagement.smartpg.security.JwtService;
import com.pgmanagement.smartpg.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    @Override
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = normalizeEmail(request.getEmail());
        ensureEmailNotRegistered(normalizedEmail);
        User savedUser = userRepository.save(buildUser(request, normalizedEmail));
        return toAuthResponse(savedUser, jwtService.generateToken(savedUser));
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.getEmail());
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.getPassword())
        );
        User user = findUserByEmail(normalizedEmail);
        ensureAccountActive(user);
        return toAuthResponse(user, jwtService.generateToken(user));
    }

    @Override
    public AuthResponse getCurrentUser(String email) {
        User user = findUserByEmail(email);
        return toAuthResponse(user, null);
    }

    private String normalizeEmail(String email) {
        return email.toLowerCase().trim();
    }

    private void ensureEmailNotRegistered(String normalizedEmail) {
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new BadRequestException("Email is already registered");
        }
    }

    private User findUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private void ensureAccountActive(User user) {
        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new BadRequestException("Account is deactivated. Contact PG Admin.");
        }
    }

    private User buildUser(RegisterRequest request, String normalizedEmail) {
        return User.builder()
                .fullName(request.getFullName().trim())
                .email(normalizedEmail)
                .phone(request.getPhone().trim())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.ROLE_TENANT)
                .active(true)
                .build();
    }

    private AuthResponse toAuthResponse(User user, String token) {
        return AuthResponse.builder()
                .token(token)
                .userId(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .role(user.getRole())
                .build();
    }
}
