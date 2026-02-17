package com.example.cianapiprocessor.repository;

import com.example.cianapiprocessor.model.UserApartment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserApartmentRepository extends JpaRepository<UserApartment, Long> {
    List<UserApartment> findByUserId(Long userId);
} 