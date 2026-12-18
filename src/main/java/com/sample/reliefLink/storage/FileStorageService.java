package com.sample.reliefLink.storage;

import com.sample.reliefLink.exception.BadRequestException;
import com.sample.reliefLink.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final long MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024;
    private static final Set<String> CERTIFICATE_CONTENT_TYPES = Set.of(
            "application/pdf",
            "image/png",
            "image/jpeg",
            "image/jpg"
    );
    private static final Set<String> PROOF_IMAGE_TYPES = Set.of(
            "image/png",
            "image/jpeg",
            "image/jpg",
            "image/webp"
    );

    private final Path rootUploadDir;

    public FileStorageService(@Value("${app.upload.dir:uploads}") String uploadDir) {
        this.rootUploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public StoredFile storeCertificate(MultipartFile file) {
        return store(file, "certificates", CERTIFICATE_CONTENT_TYPES,
                "Certificate must be a PDF, PNG, or JPG file");
    }

    public StoredFile storeProofImage(MultipartFile file) {
        return store(file, "proofs", PROOF_IMAGE_TYPES,
                "Distribution proof must be a PNG, JPG, or WEBP image");
    }

    public Resource loadAsResource(String relativePath) {
        try {
            Path resolved = rootUploadDir.resolve(relativePath).normalize();
            if (!resolved.startsWith(rootUploadDir) || !Files.exists(resolved)) {
                throw new ResourceNotFoundException("Uploaded file not found");
            }
            Resource resource = new UrlResource(resolved.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ResourceNotFoundException("Uploaded file is not readable");
            }
            return resource;
        } catch (MalformedURLException ex) {
            throw new ResourceNotFoundException("Uploaded file path is invalid");
        }
    }

    private StoredFile store(
            MultipartFile file,
            String subFolder,
            Set<String> allowedTypes,
            String invalidTypeMessage) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Uploaded file cannot be empty");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BadRequestException("File size must not exceed 5 MB");
        }

        String contentType = file.getContentType() != null
                ? file.getContentType().toLowerCase()
                : "";
        if (!allowedTypes.contains(contentType)) {
            throw new BadRequestException(invalidTypeMessage);
        }

        String originalName = sanitizeFilename(file.getOriginalFilename());
        String extension = extractExtension(originalName, contentType);
        String storedName = UUID.randomUUID() + extension;

        try {
            Path targetDir = rootUploadDir.resolve(subFolder).normalize();
            Files.createDirectories(targetDir);
            Path targetPath = targetDir.resolve(storedName).normalize();
            if (!targetPath.startsWith(targetDir)) {
                throw new BadRequestException("Invalid upload file path");
            }
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }
            return new StoredFile(
                    originalName,
                    contentType,
                    subFolder + "/" + storedName);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store uploaded file", ex);
        }
    }

    private String sanitizeFilename(String name) {
        if (name == null || name.isBlank()) {
            return "document";
        }
        String clean = Paths.get(name).getFileName().toString().replaceAll("[^a-zA-Z0-9._-]", "_");
        return clean.length() > 150 ? clean.substring(clean.length() - 150) : clean;
    }

    private String extractExtension(String filename, String contentType) {
        int dot = filename.lastIndexOf('.');
        if (dot >= 0 && dot < filename.length() - 1) {
            return filename.substring(dot).toLowerCase();
        }
        return switch (contentType) {
            case "application/pdf" -> ".pdf";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
    }

    public record StoredFile(String originalFilename, String contentType, String relativePath) {
    }
}
