package com.example.approvalflow.dto;

import jakarta.validation.constraints.NotBlank;

public record DecisionDto(
        @NotBlank(message = "actorUserId is required") String actorUserId,
        @NotBlank(message = "reason is required") String reason
) {
}
