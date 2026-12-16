package com.jobportal.dto;

import com.jobportal.model.EmploymentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record JobRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 150, message = "Title must be at most 150 characters")
        String title,

        @NotBlank(message = "Company is required")
        @Size(max = 120, message = "Company must be at most 120 characters")
        String company,

        @NotBlank(message = "Location is required")
        @Size(max = 120, message = "Location must be at most 120 characters")
        String location,

        @NotBlank(message = "Description is required")
        @Size(max = 5000, message = "Description must be at most 5000 characters")
        String description,

        @Size(max = 500, message = "Skills must be at most 500 characters")
        String skills,

        @NotNull(message = "Employment type is required")
        EmploymentType employmentType,

        @PositiveOrZero(message = "Minimum salary cannot be negative")
        Integer salaryMin,

        @PositiveOrZero(message = "Maximum salary cannot be negative")
        Integer salaryMax
) {
}
