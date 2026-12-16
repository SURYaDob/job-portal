package com.jobportal.service;

import com.jobportal.model.JobApplication;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    public void notifyApplicationSubmitted(JobApplication application) {
        log.info("Email to {}: {} applied for '{}' at {}",
                application.getJob().getRecruiter().getEmail(),
                application.getCandidate().getName(),
                application.getJob().getTitle(),
                application.getJob().getCompany());
    }

    public void notifyStatusChanged(JobApplication application) {
        log.info("Email to {}: your application for '{}' at {} is now {}",
                application.getCandidate().getEmail(),
                application.getJob().getTitle(),
                application.getJob().getCompany(),
                application.getStatus());
    }
}
