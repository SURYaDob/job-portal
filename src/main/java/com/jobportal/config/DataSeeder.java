package com.jobportal.config;

import com.jobportal.model.EmploymentType;
import com.jobportal.model.Job;
import com.jobportal.model.JobApplication;
import com.jobportal.model.Role;
import com.jobportal.model.User;
import com.jobportal.repository.ApplicationRepository;
import com.jobportal.repository.JobRepository;
import com.jobportal.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DataSeeder implements ApplicationRunner {

    private final UserRepository userRepository;
    private final JobRepository jobRepository;
    private final ApplicationRepository applicationRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean seedEnabled;

    public DataSeeder(UserRepository userRepository,
                      JobRepository jobRepository,
                      ApplicationRepository applicationRepository,
                      PasswordEncoder passwordEncoder,
                      @Value("${app.seed:false}") boolean seedEnabled) {
        this.userRepository = userRepository;
        this.jobRepository = jobRepository;
        this.applicationRepository = applicationRepository;
        this.passwordEncoder = passwordEncoder;
        this.seedEnabled = seedEnabled;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!seedEnabled || userRepository.count() > 0) {
            return;
        }

        String demoPassword = passwordEncoder.encode("Password@123");
        User candidate = userRepository.save(new User("Suraj Dobale", "candidate@demo.com", demoPassword, Role.CANDIDATE));
        User recruiter = userRepository.save(new User("Meera Kapoor", "recruiter@demo.com", demoPassword, Role.RECRUITER));
        User recruiterTwo = userRepository.save(new User("Arjun Mehta", "recruiter2@demo.com", demoPassword, Role.RECRUITER));

        Job backend = jobRepository.save(new Job(
                "Java Backend Developer",
                "TechNova Solutions",
                "Pune, Maharashtra",
                "Build REST APIs and microservices for a B2B ordering platform. You will work on Spring Boot services, MySQL schemas and integrations with payment and notification providers.\n\n"
                        + "Responsibilities:\n"
                        + "- Design and build REST APIs with Spring Boot and Spring Data JPA\n"
                        + "- Write unit and integration tests with JUnit 5 and Mockito\n"
                        + "- Review code and work with the frontend team on API contracts\n"
                        + "- Deploy services with Docker and GitHub Actions",
                "Java 17, Spring Boot, Hibernate, MySQL, REST API, Docker",
                EmploymentType.FULL_TIME, 650000, 950000, recruiter));

        jobRepository.save(new Job(
                "Full Stack Java Developer",
                "CloudMint Systems",
                "Nagpur, Maharashtra",
                "Join a product team building a multi-tenant HR and payroll SaaS. You will own features from database to UI and work closely with product and QA.\n\n"
                        + "Responsibilities:\n"
                        + "- Build features with Spring Boot, Spring Security and React\n"
                        + "- Write clean SQL queries and JPA mappings\n"
                        + "- Add integration tests and fix performance issues\n"
                        + "- Take part in sprint planning and code reviews",
                "Java, Spring Boot, Spring Security, React, MySQL, Docker",
                EmploymentType.FULL_TIME, 600000, 900000, recruiter));

        jobRepository.save(new Job(
                "Backend Developer (Contract)",
                "FinEdge Software",
                "Remote",
                "Six-month contract to extend a lending API. The work includes loan application workflows, document upload, audit logging and reporting endpoints.\n\n"
                        + "Responsibilities:\n"
                        + "- Add new REST endpoints and validation rules\n"
                        + "- Improve API security and audit trails\n"
                        + "- Write integration tests with Testcontainers\n"
                        + "- Document APIs with Swagger/OpenAPI",
                "Spring Boot, Spring Security, JWT, MySQL, JUnit 5, Swagger",
                EmploymentType.CONTRACT, 50000, 70000, recruiterTwo));

        Job portfolioJob = jobRepository.save(new Job(
                "Frontend Developer (React)",
                "PixelForge Labs",
                "Mumbai, Maharashtra",
                "Build dashboards for e-commerce sellers. You will create reusable components, charts and import/export flows.\n\n"
                        + "Responsibilities:\n"
                        + "- Build responsive UI with React and TypeScript\n"
                        + "- Manage state with Zustand and React Query\n"
                        + "- Improve page performance and accessibility\n"
                        + "- Work with designers on a shared component library",
                "React, TypeScript, JavaScript, HTML5, CSS3, REST API",
                EmploymentType.FULL_TIME, 450000, 750000, recruiterTwo));

        jobRepository.save(new Job(
                "Junior Java Developer",
                "DataBridge Analytics",
                "Bengaluru, Karnataka",
                "Work on data-heavy web applications for logistics customers. You will get mentoring, code reviews and a clear growth path.\n\n"
                        + "Responsibilities:\n"
                        + "- Write Spring Boot APIs and JPA entities\n"
                        + "- Build reports and Excel exports\n"
                        + "- Fix bugs and write tests\n"
                        + "- Learn Docker and CI/CD practices",
                "Core Java, Spring Boot, Hibernate, MySQL, JUnit 5",
                EmploymentType.FULL_TIME, 350000, 550000, recruiter));

        jobRepository.save(new Job(
                "Software Engineering Intern",
                "ByteBloom Studio",
                "Pune, Maharashtra",
                "A six-month internship in a product studio. You will pair with senior engineers and ship small features to production.\n\n"
                        + "Responsibilities:\n"
                        + "- Build CRUD modules with Spring Boot and MySQL\n"
                        + "- Write tests for new endpoints\n"
                        + "- Fix UI bugs in existing web pages\n"
                        + "- Present your work at the end of the internship",
                "Java, Spring Boot, MySQL, HTML5, CSS3, Git",
                EmploymentType.INTERNSHIP, 15000, 25000, recruiterTwo));

        applicationRepository.save(new JobApplication(
                portfolioJob,
                candidate,
                "I am a full stack developer with 1 year of experience in React, JavaScript and Spring Boot. I like building practical dashboards and clean UI components. I would love to join PixelForge Labs.",
                null, null));
    }
}
