package com.example.approvalflow.dto;

import com.example.approvalflow.enums.RequestCategory;
import com.example.approvalflow.enums.RequestPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateRequestDto(
        @NotBlank(message = "Title is required") String title,
        @NotBlank(message = "Description is required") String description,
        @NotNull(message = "Category is required") RequestCategory category,
        @NotNull(message = "Priority is required") RequestPriority priority,
        @NotBlank(message = "createdByUserId is required") String createdByUserId
) {
}
