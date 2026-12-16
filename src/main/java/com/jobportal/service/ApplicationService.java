package com.jobportal.service;

import com.jobportal.dto.JobApplicationResponse;
import com.jobportal.exception.BadRequestException;
import com.jobportal.exception.ConflictException;
import com.jobportal.exception.NotFoundException;
import com.jobportal.model.ApplicationStatus;
import com.jobportal.model.Job;
import com.jobportal.model.JobApplication;
import com.jobportal.model.Role;
import com.jobportal.model.User;
import com.jobportal.repository.ApplicationRepository;
import org.springframework.core.io.Resource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final JobService jobService;
    private final AuthService authService;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;

    public ApplicationService(ApplicationRepository applicationRepository,
                              JobService jobService,
                              AuthService authService,
                              FileStorageService fileStorageService,
                              NotificationService notificationService) {
        this.applicationRepository = applicationRepository;
        this.jobService = jobService;
        this.authService = authService;
        this.fileStorageService = fileStorageService;
        this.notificationService = notificationService;
    }

    @Transactional
    public JobApplicationResponse apply(String candidateEmail, Long jobId, String coverLetter,
                                        MultipartFile resume) {
        User candidate = authService.requireUser(candidateEmail);
        if (candidate.getRole() != Role.CANDIDATE) {
            throw new AccessDeniedException("Only candidates can apply to jobs");
        }
        if (coverLetter != null && coverLetter.length() > 2000) {
            throw new BadRequestException("Cover letter must be at most 2000 characters");
        }
        Job job = jobService.requireActiveJob(jobId);
        if (applicationRepository.existsByJobIdAndCandidateId(jobId, candidate.getId())) {
            throw new ConflictException("You already applied to this job");
        }

        String storedName = null;
        String originalName = null;
        if (resume != null && !resume.isEmpty()) {
            FileStorageService.StoredFile stored = fileStorageService.storeResume(resume);
            storedName = stored.storedName();
            originalName = stored.originalName();
        }

        String letter = (coverLetter == null || coverLetter.isBlank()) ? null : coverLetter.trim();
        JobApplication application = new JobApplication(job, candidate, letter, originalName, storedName);
        try {
            JobApplication saved = applicationRepository.save(application);
            notificationService.notifyApplicationSubmitted(saved);
            return JobApplicationResponse.from(saved);
        } catch (RuntimeException ex) {
            fileStorageService.deleteQuietly(storedName);
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public List<JobApplicationResponse> myApplications(String candidateEmail) {
        User candidate = authService.requireUser(candidateEmail);
        return applicationRepository.findByCandidateIdOrderByAppliedAtDesc(candidate.getId())
                .stream()
                .map(JobApplicationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<JobApplicationResponse> applicationsForJob(String recruiterEmail, Long jobId) {
        User recruiter = authService.requireUser(recruiterEmail);
        jobService.requireOwnedJob(jobId, recruiter);
        return applicationRepository.findByJobIdOrderByAppliedAtDesc(jobId)
                .stream()
                .map(JobApplicationResponse::from)
                .toList();
    }

    @Transactional
    public JobApplicationResponse updateStatus(String recruiterEmail, Long applicationId, ApplicationStatus status) {
        User recruiter = authService.requireUser(recruiterEmail);
        JobApplication application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new NotFoundException("Application not found"));
        if (!application.getJob().getRecruiter().getId().equals(recruiter.getId())) {
            throw new AccessDeniedException("You can only update applications for your own jobs");
        }
        application.setStatus(status);
        JobApplication saved = applicationRepository.save(application);
        notificationService.notifyStatusChanged(saved);
        return JobApplicationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public ResumeDownload loadResume(String userEmail, Long applicationId) {
        User user = authService.requireUser(userEmail);
        JobApplication application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new NotFoundException("Application not found"));
        boolean isCandidate = application.getCandidate().getId().equals(user.getId());
        boolean isJobRecruiter = application.getJob().getRecruiter().getId().equals(user.getId());
        if (!isCandidate && !isJobRecruiter) {
            throw new AccessDeniedException("You cannot download this resume");
        }
        if (application.getResumeStoredName() == null) {
            throw new NotFoundException("No resume attached to this application");
        }
        Resource resource = fileStorageService.load(application.getResumeStoredName());
        return new ResumeDownload(resource,
                application.getResumeFileName(),
                fileStorageService.contentTypeFor(application.getResumeStoredName()));
    }

    public record ResumeDownload(Resource resource, String filename, String contentType) {
    }
}
