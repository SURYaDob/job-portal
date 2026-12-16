package com.jobportal.dto;

import com.jobportal.model.EmploymentType;
import com.jobportal.model.Job;

import java.time.Instant;

public record JobResponse(
        Long id,
        String title,
        String company,
        String location,
        String description,
        String skills,
        EmploymentType employmentType,
        Integer salaryMin,
        Integer salaryMax,
        boolean active,
        Long recruiterId,
        String recruiterName,
        Instant createdAt
) {

    public static JobResponse from(Job job) {
        return new JobResponse(
                job.getId(),
                job.getTitle(),
                job.getCompany(),
                job.getLocation(),
                job.getDescription(),
                job.getSkills(),
                job.getEmploymentType(),
                job.getSalaryMin(),
                job.getSalaryMax(),
                job.isActive(),
                job.getRecruiter().getId(),
                job.getRecruiter().getName(),
                job.getCreatedAt()
        );
    }
}
