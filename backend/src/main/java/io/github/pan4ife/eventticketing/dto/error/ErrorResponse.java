package io.github.pan4ife.eventticketing.dto.error;

import io.github.pan4ife.eventticketing.dto.auth.ValidationError;
import java.time.LocalDateTime;
import java.util.List;

public record ErrorResponse(
        LocalDateTime timestamp,
        int status,
        String error,
        String message,
        String path,
        List<ValidationError> validationErrors) {}
