package com.jobportal.dto;

import com.jobportal.model.ApplicationStatus;
import com.jobportal.model.JobApplication;

import java.time.Instant;

public record JobApplicationResponse(
        Long id,
        Long jobId,
        String jobTitle,
        String company,
        Long candidateId,
        String candidateName,
        String candidateEmail,
        String coverLetter,
        String resumeFileName,
        boolean hasResume,
        ApplicationStatus status,
        Instant appliedAt
) {

    public static JobApplicationResponse from(JobApplication application) {
        return new JobApplicationResponse(
                application.getId(),
                application.getJob().getId(),
                application.getJob().getTitle(),
                application.getJob().getCompany(),
                application.getCandidate().getId(),
                application.getCandidate().getName(),
                application.getCandidate().getEmail(),
                application.getCoverLetter(),
                application.getResumeFileName(),
                application.getResumeStoredName() != null,
                application.getStatus(),
                application.getAppliedAt()
        );
    }
}
