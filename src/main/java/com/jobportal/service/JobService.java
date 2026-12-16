package com.jobportal.service;

import com.jobportal.dto.JobRequest;
import com.jobportal.dto.JobResponse;
import com.jobportal.dto.PageResponse;
import com.jobportal.exception.BadRequestException;
import com.jobportal.exception.NotFoundException;
import com.jobportal.model.EmploymentType;
import com.jobportal.model.Job;
import com.jobportal.model.User;
import com.jobportal.repository.JobRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class JobService {

    private final JobRepository jobRepository;
    private final AuthService authService;

    public JobService(JobRepository jobRepository, AuthService authService) {
        this.jobRepository = jobRepository;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public PageResponse<JobResponse> search(String keyword, String location, EmploymentType type,
                                            int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Job> result = jobRepository.search(clean(keyword), clean(location), type, pageable);
        return PageResponse.from(result.map(JobResponse::from));
    }

    @Transactional(readOnly = true)
    public JobResponse getActiveJob(Long id) {
        Job job = jobRepository.findById(id)
                .filter(Job::isActive)
                .orElseThrow(() -> new NotFoundException("Job not found"));
        return JobResponse.from(job);
    }

    @Transactional(readOnly = true)
    public List<JobResponse> myJobs(String recruiterEmail) {
        User recruiter = authService.requireUser(recruiterEmail);
        return jobRepository.findByRecruiterIdOrderByCreatedAtDesc(recruiter.getId())
                .stream()
                .map(JobResponse::from)
                .toList();
    }

    @Transactional
    public JobResponse createJob(String recruiterEmail, JobRequest request) {
        validateSalary(request.salaryMin(), request.salaryMax());
        User recruiter = authService.requireUser(recruiterEmail);
        Job job = new Job(
                request.title().trim(),
                request.company().trim(),
                request.location().trim(),
                request.description().trim(),
                clean(request.skills()),
                request.employmentType(),
                request.salaryMin(),
                request.salaryMax(),
                recruiter
        );
        return JobResponse.from(jobRepository.save(job));
    }

    @Transactional
    public JobResponse updateJob(String recruiterEmail, Long jobId, JobRequest request) {
        validateSalary(request.salaryMin(), request.salaryMax());
        User recruiter = authService.requireUser(recruiterEmail);
        Job job = requireOwnedJob(jobId, recruiter);
        job.setTitle(request.title().trim());
        job.setCompany(request.company().trim());
        job.setLocation(request.location().trim());
        job.setDescription(request.description().trim());
        job.setSkills(clean(request.skills()));
        job.setEmploymentType(request.employmentType());
        job.setSalaryMin(request.salaryMin());
        job.setSalaryMax(request.salaryMax());
        return JobResponse.from(jobRepository.save(job));
    }

    @Transactional
    public void closeJob(String recruiterEmail, Long jobId) {
        User recruiter = authService.requireUser(recruiterEmail);
        Job job = requireOwnedJob(jobId, recruiter);
        job.setActive(false);
        jobRepository.save(job);
    }

    @Transactional(readOnly = true)
    public Job requireActiveJob(Long jobId) {
        return jobRepository.findById(jobId)
                .filter(Job::isActive)
                .orElseThrow(() -> new NotFoundException("Job not found"));
    }

    @Transactional(readOnly = true)
    public Job requireOwnedJob(Long jobId, User recruiter) {
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new NotFoundException("Job not found"));
        if (!job.getRecruiter().getId().equals(recruiter.getId())) {
            throw new AccessDeniedException("You can only manage your own jobs");
        }
        return job;
    }

    private void validateSalary(Integer salaryMin, Integer salaryMax) {
        if (salaryMin != null && salaryMax != null && salaryMax < salaryMin) {
            throw new BadRequestException("Maximum salary must be greater than or equal to minimum salary");
        }
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
