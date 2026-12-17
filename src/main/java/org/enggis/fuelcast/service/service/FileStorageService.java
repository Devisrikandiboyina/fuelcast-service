package org.enggis.fuelcast.service.service;

import org.enggis.fuelcast.service.exception.BusinessValidationException;
import org.enggis.fuelcast.service.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/** Evidence files on local disk. File names are random, and only names are ever resolved, never paths. */
@Service
public class FileStorageService {

    private static final String URL_PREFIX = "/api/fuelcast/files/";

    private final Path root;

    public FileStorageService(@Value("${fuelcast.app.storage.local-dir:./uploads}") String localDir) throws IOException {
        this.root = Paths.get(localDir).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    public String store(MultipartFile file, String category) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new BusinessValidationException("Uploaded file cannot be empty");
        }
        String original = file.getOriginalFilename() != null ? file.getOriginalFilename() : "file.bin";
        int dot = original.lastIndexOf('.');
        String extension = dot >= 0 ? original.substring(dot).replaceAll("[^a-zA-Z0-9.]", "") : "";
        String name = category.replaceAll("[^a-zA-Z0-9_-]", "") + "_" + UUID.randomUUID() + extension;
        Files.copy(file.getInputStream(), resolve(name), StandardCopyOption.REPLACE_EXISTING);
        return name;
    }

    public String urlOf(String fileName) {
        return URL_PREFIX + fileName;
    }

    public Path find(String fileName) {
        Path path = resolve(fileName);
        if (!Files.isRegularFile(path)) {
            throw new ResourceNotFoundException("File not found: " + fileName);
        }
        return path;
    }

    public byte[] readByUrl(String url) {
        if (!url.startsWith(URL_PREFIX)) {
            throw new BusinessValidationException("Upload the photo before reading it");
        }
        try {
            return Files.readAllBytes(find(url.substring(URL_PREFIX.length())));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path resolve(String fileName) {
        Path path = root.resolve(fileName).normalize();
        if (!root.equals(path.getParent())) {
            throw new BusinessValidationException("Invalid file name");
        }
        return path;
    }
}
