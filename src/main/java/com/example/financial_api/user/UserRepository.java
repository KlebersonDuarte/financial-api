package com.example.financial_api.user;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

// Spring Data writes the implementation for you. The method names ARE the queries:
// findByEmail -> select * from users where email = ?
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
