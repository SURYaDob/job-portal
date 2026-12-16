package com.jobportal.service;

import com.jobportal.exception.BadRequestException;
import com.jobportal.exception.NotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "docx");

    private final Path baseDir;
    private final long maxBytes;

    public FileStorageService(@Value("${app.storage.resume-dir}") String resumeDir,
                              @Value("${app.storage.max-resume-bytes}") long maxBytes) {
        this.baseDir = Paths.get(resumeDir).toAbsolutePath().normalize();
        this.maxBytes = maxBytes;
    }

    public StoredFile storeResume(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Resume file is empty");
        }
        if (file.getSize() > maxBytes) {
            throw new BadRequestException("Resume file must be 5 MB or smaller");
        }
        String originalName = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().trim();
        if (originalName.isEmpty()) {
            throw new BadRequestException("Resume file name is missing");
        }
        String extension = extensionOf(originalName);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BadRequestException("Only PDF and DOCX resumes are allowed");
        }

        String storedName = UUID.randomUUID() + "." + extension;
        try {
            Files.createDirectories(baseDir);
            Path target = baseDir.resolve(storedName).normalize();
            if (!target.startsWith(baseDir)) {
                throw new BadRequestException("Invalid file name");
            }
            try (var inputStream = file.getInputStream()) {
                Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Could not store resume file", ex);
        }
        return new StoredFile(originalName, storedName);
    }

    public Resource load(String storedName) {
        if (storedName == null || storedName.contains("/") || storedName.contains("\\") || storedName.contains("..")) {
            throw new BadRequestException("Invalid file name");
        }
        Path file = baseDir.resolve(storedName).normalize();
        if (!file.startsWith(baseDir) || !Files.isRegularFile(file)) {
            throw new NotFoundException("Resume file not found");
        }
        return new FileSystemResource(file);
    }

    public void deleteQuietly(String storedName) {
        if (storedName == null || storedName.contains("/") || storedName.contains("\\") || storedName.contains("..")) {
            return;
        }
        try {
            Files.deleteIfExists(baseDir.resolve(storedName).normalize());
        } catch (IOException ignored) {
            // Best effort cleanup
        }
    }

    public String contentTypeFor(String storedName) {
        String extension = extensionOf(storedName);
        if ("pdf".equals(extension)) {
            return "application/pdf";
        }
        return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    }

    private String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "";
        }
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public record StoredFile(String originalName, String storedName) {
    }
}
