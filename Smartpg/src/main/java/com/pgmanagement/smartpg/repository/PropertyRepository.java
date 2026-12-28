package com.pgmanagement.smartpg.repository;

import com.pgmanagement.smartpg.entity.Property;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PropertyRepository extends JpaRepository<Property, Long> {
    List<Property> findByActiveTrue();
}
