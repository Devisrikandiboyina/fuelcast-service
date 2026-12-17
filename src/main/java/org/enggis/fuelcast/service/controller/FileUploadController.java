package org.enggis.fuelcast.service.controller;

import lombok.RequiredArgsConstructor;
import org.enggis.fuelcast.service.service.FileStorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.enggis.fuelcast.service.dto.response.ApiResponse;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

@RestController
@RequestMapping("/files")
@RequiredArgsConstructor
@Tag(name = "Evidence & Document Storage", description = "Multipart upload for meter evidence, correction proofs & delivery challans")
public class FileUploadController {

    private final FileStorageService fileStorage;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload meter image, correction evidence, or challan document")
    public ResponseEntity<ApiResponse<Map<String, String>>> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "category", defaultValue = "evidence") String category) throws IOException {
        String storedName = fileStorage.store(file, category);
        return ResponseEntity.ok(ApiResponse.<Map<String, String>>builder()
                .data(Map.of(
                        "fileName", storedName,
                        "url", fileStorage.urlOf(storedName),
                        "contentType", file.getContentType() != null ? file.getContentType() : "application/octet-stream"
                ))
                .message("File uploaded successfully")
                .build());
    }

    @GetMapping("/{fileName}")
    @Operation(summary = "Download/view uploaded evidence file")
    public ResponseEntity<Resource> getFile(@PathVariable String fileName) throws IOException {
        Path filePath = fileStorage.find(fileName);
        Resource resource = new UrlResource(filePath.toUri());
        String contentType = Files.probeContentType(filePath);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType != null ? contentType : "application/octet-stream"))
                .body(resource);
    }
}

