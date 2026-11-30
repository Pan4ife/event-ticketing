package io.github.pan4ife.eventticketing.controller;

import io.github.pan4ife.eventticketing.dto.auth.AuthResponse;
import io.github.pan4ife.eventticketing.dto.auth.RegisterRequest;
import io.github.pan4ife.eventticketing.dto.auth.UserResponse;
import io.github.pan4ife.eventticketing.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {

        UserResponse newUser = authService.register(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(new AuthResponse(newUser));
    }
}
