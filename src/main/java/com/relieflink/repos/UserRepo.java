package com.relieflink.repos;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import com.relieflink.models.User;

public interface UserRepo
        extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}