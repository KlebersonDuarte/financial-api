package com.example.financial_api.user;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.financial_api.exception.ConflictException;
import com.example.financial_api.exception.InvalidCredentialsException;
import com.example.financial_api.security.JwtService;
import com.example.financial_api.user.dto.LoginRequest;
import com.example.financial_api.user.dto.LoginResponse;
import com.example.financial_api.user.dto.RegisterRequest;
import com.example.financial_api.user.dto.UserResponse;

// The service layer holds the business rules. Controllers only translate HTTP to method
// calls; repositories only talk to the database.
@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    // Used when the email does not exist, so that the answer takes as long as a real check
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = normalize(request.email());

        if (users.existsByEmail(email)) {
            throw new ConflictException("EMAIL_ALREADY_REGISTERED", "An account with this email already exists");
        }

        User user = new User(request.name().trim(), email, passwordEncoder.encode(request.password()), Role.USER);
        return UserResponse.from(users.save(user));
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        User user = users.findByEmail(normalize(request.email())).orElse(null);

        if (user == null) {
            passwordEncoder.matches(request.password(), dummyHash); // burn the same time as a real check
            throw new InvalidCredentialsException();
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        return new LoginResponse(
                jwtService.generateToken(user), "Bearer", jwtService.expiresInSeconds(), UserResponse.from(user));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase();
    }
}
