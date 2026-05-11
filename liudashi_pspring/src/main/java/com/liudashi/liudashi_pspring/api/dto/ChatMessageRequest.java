package com.liudashi.liudashi_pspring.api.dto;

import jakarta.validation.constraints.NotBlank;

public record ChatMessageRequest(
        @NotBlank String sessionId,
        @NotBlank String message,
        String userId,
        Double latitude,
        Double longitude,
        String weatherCity
) {
}
