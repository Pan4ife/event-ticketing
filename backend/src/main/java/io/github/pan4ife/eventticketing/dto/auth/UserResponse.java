package io.github.pan4ife.eventticketing.dto.auth;

import io.github.pan4ife.eventticketing.domain.Role;

public record UserResponse(Long id, String email, String firstName, String lastName, Role role) {}
