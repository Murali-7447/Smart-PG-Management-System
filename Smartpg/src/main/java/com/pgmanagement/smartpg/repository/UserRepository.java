package com.pgmanagement.smartpg.repository;

import com.pgmanagement.smartpg.entity.Role;
import com.pgmanagement.smartpg.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    boolean existsByEmailIgnoreCase(String email);
    List<User> findByRoleOrderByCreatedAtDesc(Role role);
    List<User> findByRoleInAndActiveTrue(List<Role> roles);
}
