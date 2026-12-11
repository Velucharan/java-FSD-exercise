package com.example.approvalflow.dto;

import jakarta.validation.constraints.NotBlank;

public record ActionRemarksDto(
        @NotBlank(message = "actorUserId is required") String actorUserId,
        String remarks
) {
}
