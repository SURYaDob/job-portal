package com.jobportal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JobPortalFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@example.com";
    }

    private String register(String name, String email, String role) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", name,
                                "email", email,
                                "password", "Password@123",
                                "role", role))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private Map<String, Object> jobPayload(String title, String company, String location,
                                           String skills, String type, int min, int max) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", title);
        payload.put("company", company);
        payload.put("location", location);
        payload.put("description", "Build and maintain backend services.\nWork with the product team.");
        payload.put("skills", skills);
        payload.put("employmentType", type);
        payload.put("salaryMin", min);
        payload.put("salaryMax", max);
        return payload;
    }

    private long createJob(String token, Map<String, Object> payload) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/jobs")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private MockMultipartFile resumeFile(String filename, String content) {
        return new MockMultipartFile("resume", filename, "application/pdf",
                content.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void jobCrudSearchAndAuthorization() throws Exception {
        String recruiterToken = register("Recruiter One", uniqueEmail("recruiter"), "RECRUITER");
        String otherRecruiterToken = register("Recruiter Two", uniqueEmail("recruiter"), "RECRUITER");
        String candidateToken = register("Candidate One", uniqueEmail("candidate"), "CANDIDATE");
        String marker = UUID.randomUUID().toString().substring(0, 8);

        long javaJobId = createJob(recruiterToken,
                jobPayload("Java Developer " + marker, "TechNova", "Pune", "Java, Spring Boot, MySQL", "FULL_TIME", 600000, 900000));
        long reactJobId = createJob(recruiterToken,
                jobPayload("React Developer " + marker, "PixelForge", "Mumbai", "React, TypeScript", "FULL_TIME", 500000, 800000));
        long internJobId = createJob(recruiterToken,
                jobPayload("Java Intern " + marker, "ByteBloom", "Remote", "Java, MySQL", "INTERNSHIP", 15000, 25000));

        // Public search by keyword
        mockMvc.perform(get("/api/jobs").param("keyword", marker))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].active").value(true));

        // Search by location
        mockMvc.perform(get("/api/jobs").param("keyword", marker).param("location", "pune"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Java Developer " + marker));

        // Search by skill and type
        mockMvc.perform(get("/api/jobs").param("keyword", "spring boot").param("type", "FULL_TIME").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].title").value(org.hamcrest.Matchers.hasItem("Java Developer " + marker)));

        mockMvc.perform(get("/api/jobs").param("keyword", marker).param("type", "INTERNSHIP"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(internJobId));

        // Pagination
        mockMvc.perform(get("/api/jobs").param("keyword", marker).param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        // Public detail
        mockMvc.perform(get("/api/jobs/" + javaJobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Java Developer " + marker))
                .andExpect(jsonPath("$.recruiterName").value("Recruiter One"));

        // Recruiter's own list
        mockMvc.perform(get("/api/recruiter/jobs").header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        // Candidate cannot create a job
        mockMvc.perform(post("/api/jobs")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                jobPayload("Not allowed", "X", "Y", "Z", "FULL_TIME", 1, 2))))
                .andExpect(status().isForbidden());

        // Validation on create
        mockMvc.perform(post("/api/jobs")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                jobPayload("", "X", "Y", "Z", "FULL_TIME", 100, 50))))
                .andExpect(status().isBadRequest());

        // Salary range check
        mockMvc.perform(post("/api/jobs")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                jobPayload("Bad salary", "X", "Y", "Z", "FULL_TIME", 100, 50))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Maximum salary must be greater than or equal to minimum salary"));

        // Another recruiter cannot update or close the job
        mockMvc.perform(put("/api/jobs/" + reactJobId)
                        .header("Authorization", "Bearer " + otherRecruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                jobPayload("Hijacked", "X", "Y", "Z", "FULL_TIME", 1, 2))))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/jobs/" + reactJobId)
                        .header("Authorization", "Bearer " + otherRecruiterToken))
                .andExpect(status().isForbidden());

        // Owner updates the job
        mockMvc.perform(put("/api/jobs/" + reactJobId)
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                jobPayload("Senior React Developer " + marker, "PixelForge", "Pune", "React, TypeScript", "CONTRACT", 700000, 1000000))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Senior React Developer " + marker))
                .andExpect(jsonPath("$.employmentType").value("CONTRACT"))
                .andExpect(jsonPath("$.location").value("Pune"));

        // Owner closes the job: hidden from public search and detail
        mockMvc.perform(delete("/api/jobs/" + reactJobId)
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/jobs/" + reactJobId))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/jobs").param("keyword", marker))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(get("/api/jobs/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void fullApplicationFlowWithResumeAndStatusUpdates() throws Exception {
        String recruiterToken = register("Hiring Manager", uniqueEmail("recruiter"), "RECRUITER");
        String otherRecruiterToken = register("Other Manager", uniqueEmail("recruiter"), "RECRUITER");
        String candidateToken = register("Suraj Candidate", uniqueEmail("candidate"), "CANDIDATE");
        String otherCandidateToken = register("Second Candidate", uniqueEmail("candidate"), "CANDIDATE");
        String marker = UUID.randomUUID().toString().substring(0, 8);

        long jobId = createJob(recruiterToken,
                jobPayload("Full Stack Java Developer " + marker, "CloudMint", "Nagpur",
                        "Java, Spring Boot, JavaScript", "FULL_TIME", 700000, 1000000));
        long closedJobId = createJob(recruiterToken,
                jobPayload("Closed Role " + marker, "CloudMint", "Nagpur",
                        "Java", "FULL_TIME", 500000, 600000));
        mockMvc.perform(delete("/api/jobs/" + closedJobId)
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isNoContent());

        // Candidate applies with resume and cover letter
        MockMultipartFile resume = resumeFile("suraj-resume.pdf", "%PDF-1.4 fake resume content");
        MvcResult applyResult = mockMvc.perform(multipart("/api/jobs/" + jobId + "/apply")
                        .file(resume)
                        .param("coverLetter", "I have one year of full stack experience.")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("APPLIED"))
                .andExpect(jsonPath("$.jobTitle").value("Full Stack Java Developer " + marker))
                .andExpect(jsonPath("$.candidateName").value("Suraj Candidate"))
                .andExpect(jsonPath("$.coverLetter").value("I have one year of full stack experience."))
                .andExpect(jsonPath("$.resumeFileName").value("suraj-resume.pdf"))
                .andExpect(jsonPath("$.hasResume").value(true))
                .andReturn();
        long applicationId = objectMapper.readTree(applyResult.getResponse().getContentAsString()).get("id").asLong();

        // Duplicate application is rejected
        mockMvc.perform(multipart("/api/jobs/" + jobId + "/apply")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You already applied to this job"));

        // Only PDF and DOCX resumes are accepted
        mockMvc.perform(multipart("/api/jobs/" + jobId + "/apply")
                        .file(resumeFile("resume.docx", "docx bytes"))
                        .header("Authorization", "Bearer " + otherCandidateToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.resumeFileName").value("resume.docx"));

        String thirdCandidateToken = register("Third Candidate", uniqueEmail("candidate"), "CANDIDATE");
        long anotherJobId = createJob(recruiterToken,
                jobPayload("Other Role " + marker, "CloudMint", "Remote", "Java", "CONTRACT", 400000, 600000));
        mockMvc.perform(multipart("/api/jobs/" + anotherJobId + "/apply")
                        .file(resumeFile("malware.exe", "bad"))
                        .header("Authorization", "Bearer " + thirdCandidateToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Only PDF and DOCX resumes are allowed"));

        // Recruiters cannot apply
        mockMvc.perform(multipart("/api/jobs/" + anotherJobId + "/apply")
                        .header("Authorization", "Bearer " + otherRecruiterToken))
                .andExpect(status().isForbidden());

        // Applying to a closed job is rejected
        mockMvc.perform(multipart("/api/jobs/" + closedJobId + "/apply")
                        .header("Authorization", "Bearer " + thirdCandidateToken))
                .andExpect(status().isNotFound());

        // Candidate sees own applications
        mockMvc.perform(get("/api/applications/me").header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(applicationId))
                .andExpect(jsonPath("$[0].status").value("APPLIED"));

        // Recruiter sees applicants for own job
        mockMvc.perform(get("/api/jobs/" + jobId + "/applications")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].candidateName").value(
                        org.hamcrest.Matchers.hasItems("Suraj Candidate", "Second Candidate")));

        // Other recruiter cannot view applications
        mockMvc.perform(get("/api/jobs/" + jobId + "/applications")
                        .header("Authorization", "Bearer " + otherRecruiterToken))
                .andExpect(status().isForbidden());

        // Candidates cannot list job applications as recruiter or see others' applications
        mockMvc.perform(get("/api/jobs/" + jobId + "/applications")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/applications/me").header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isForbidden());

        // Recruiter shortlists the first application
        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SHORTLISTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHORTLISTED"));

        // Other recruiter cannot change the status
        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .header("Authorization", "Bearer " + otherRecruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REJECTED\"}"))
                .andExpect(status().isForbidden());

        // Candidate cannot change own status
        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"HIRED\"}"))
                .andExpect(status().isForbidden());

        // Invalid status value is rejected
        mockMvc.perform(patch("/api/applications/" + applicationId + "/status")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"UNKNOWN\"}"))
                .andExpect(status().isBadRequest());

        // Candidate sees updated status
        mockMvc.perform(get("/api/applications/me").header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("SHORTLISTED"));

        // Recruiter downloads the resume
        mockMvc.perform(get("/api/applications/" + applicationId + "/resume")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("suraj-resume.pdf")))
                .andExpect(content().string("%PDF-1.4 fake resume content"));

        // Applicant can download own resume too
        mockMvc.perform(get("/api/applications/" + applicationId + "/resume")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk());

        // Other users cannot download the resume
        mockMvc.perform(get("/api/applications/" + applicationId + "/resume")
                        .header("Authorization", "Bearer " + otherCandidateToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/applications/" + applicationId + "/resume")
                        .header("Authorization", "Bearer " + otherRecruiterToken))
                .andExpect(status().isForbidden());

        // Application without resume reports no file
        MvcResult noResumeResult = mockMvc.perform(multipart("/api/jobs/" + anotherJobId + "/apply")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasResume").value(false))
                .andReturn();
        long noResumeId = objectMapper.readTree(noResumeResult.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(get("/api/applications/" + noResumeId + "/resume")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isNotFound());
    }
}
