package io.github.pan4ife.eventticketing.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @Email(message = "Wrong email format")
        @NotBlank(message = "Email cannot be empty")
        @Size(max = 255, message = "Email must be at most 255 characters")
        String email,

        @NotBlank(message = "Password cannot be empty")
        @Size(min = 8, max = 72, message = "Password must be from 8 to 72 characters")
        String password,

        @NotBlank(message = "First Name cannot be empty")
        @Size(max = 100, message = "First name must be at most 100 characters")
        String firstName,

        @NotBlank(message = "Last Name cannot be empty")
        @Size(max = 100, message = "Last name must be at most 100 characters")
        String lastName) {
    public RegisterRequest {
        if (email != null) {
            email = email.strip();
        }
    }
}
