package com.pgmanagement.smartpg.service.impl;

import com.pgmanagement.smartpg.dto.staff.CreateWardenRequest;
import com.pgmanagement.smartpg.dto.staff.WardenResponse;
import com.pgmanagement.smartpg.entity.Role;
import com.pgmanagement.smartpg.entity.User;
import com.pgmanagement.smartpg.exception.BadRequestException;
import com.pgmanagement.smartpg.exception.ResourceNotFoundException;
import com.pgmanagement.smartpg.repository.UserRepository;
import com.pgmanagement.smartpg.service.StaffService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class StaffServiceImpl implements StaffService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public WardenResponse createWarden(CreateWardenRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new BadRequestException("Email is already registered");
        }

        User warden = User.builder()
                .fullName(request.getFullName().trim())
                .email(normalizedEmail)
                .phone(request.getPhone().trim())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.ROLE_WARDEN)
                .active(true)
                .build();

        return toWardenResponse(userRepository.save(warden));
    }

    @Override
    @Transactional(readOnly = true)
    public List<WardenResponse> getAllWardens() {
        return userRepository.findByRoleOrderByCreatedAtDesc(Role.ROLE_WARDEN)
                .stream()
                .map(this::toWardenResponse)
                .toList();
    }

    @Override
    @Transactional
    public WardenResponse toggleWardenStatus(Long wardenId) {
        User warden = userRepository.findById(wardenId)
                .orElseThrow(() -> new ResourceNotFoundException("Warden not found with id: " + wardenId));

        if (warden.getRole() != Role.ROLE_WARDEN) {
            throw new BadRequestException("User is not a warden");
        }

        warden.setActive(!Boolean.TRUE.equals(warden.getActive()));
        return toWardenResponse(userRepository.save(warden));
    }

    private WardenResponse toWardenResponse(User user) {
        return WardenResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .active(user.getActive())
                .createdAt(user.getCreatedAt())
                .build();
    }
}
