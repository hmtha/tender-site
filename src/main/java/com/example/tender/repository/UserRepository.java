package com.example.tender.repository;

import com.example.tender.domain.Role;
import com.example.tender.domain.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    Page<User> findByUsernameContainingIgnoreCaseOrCompanyNameContainingIgnoreCaseOrRealNameContainingIgnoreCase(
            String username, String companyName, String realName, Pageable pageable);

    Page<User> findByRole(Role role, Pageable pageable);

    long countByRole(Role role);
}
