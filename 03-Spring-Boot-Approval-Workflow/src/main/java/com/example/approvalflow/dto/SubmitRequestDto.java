package com.example.approvalflow.dto;

import jakarta.validation.constraints.NotBlank;

public record SubmitRequestDto(
        @NotBlank(message = "reviewerId is required") String reviewerId,
        String remarks
) {
}
