package io.github.pan4ife.eventticketing.service;

import io.github.pan4ife.eventticketing.domain.Role;
import io.github.pan4ife.eventticketing.domain.User;
import io.github.pan4ife.eventticketing.dto.auth.RegisterRequest;
import io.github.pan4ife.eventticketing.dto.auth.UserResponse;
import io.github.pan4ife.eventticketing.exception.ConflictException;
import io.github.pan4ife.eventticketing.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserResponse register(RegisterRequest request) {

        String normalizedEmail = request.email().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("Current email already exists");
        }

        User user = new User();

        user.setEmail(normalizedEmail);

        user.setPasswordHash(passwordEncoder.encode(request.password()));

        user.setRole(Role.USER);

        user.setFirstName(request.firstName());

        user.setLastName(request.lastName());

        User savedUser = userRepository.save(user);

        return new UserResponse(
                savedUser.getId(),
                savedUser.getEmail(),
                savedUser.getFirstName(),
                savedUser.getLastName(),
                savedUser.getRole());
    }
}
