package com.rhythmmaster.controller;

import com.rhythmmaster.entity.Track;
import com.rhythmmaster.entity.dto.ApiResponse;
import com.rhythmmaster.service.TrackService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/tracks")
@RequiredArgsConstructor
public class TrackController {

    private final TrackService trackService;

    @Value("${rhythm.music-base-path:./music}")
    private String musicBasePath;

    /**
     * Get paginated track list.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> listTracks(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        Map<String, Object> result = trackService.listTracks(page, pageSize);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Search tracks by keyword.
     */
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<Map<String, Object>>> searchTracks(
            @RequestParam String q,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        Map<String, Object> result = trackService.searchTracks(q, page, pageSize);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Scan local directory for audio files and populate the database.
     */
    @PostMapping("/scan")
    public ResponseEntity<ApiResponse<Map<String, Object>>> scanDirectory(
            @RequestParam(required = false) String path) {
        Map<String, Object> result = trackService.scanDirectory(path);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Get track by track_id.
     */
    @GetMapping("/{trackId}")
    public ResponseEntity<ApiResponse<Track>> getTrack(@PathVariable String trackId) {
        Track track = trackService.getTrackById(trackId);
        if (track == null) {
            return ResponseEntity.ok(ApiResponse.error(404, "曲目不存在"));
        }
        return ResponseEntity.ok(ApiResponse.success(track));
    }

    /**
     * Get track by subDir and filename.
     */
    @GetMapping("/{subDir}/{filename:.+}")
    public ResponseEntity<ApiResponse<Track>> getTrackBySubDir(
            @PathVariable String subDir,
            @PathVariable String filename) {
        Track track = trackService.getTrackBySubDirAndFilename(subDir, filename);
        if (track == null) {
            return ResponseEntity.ok(ApiResponse.error(404, "曲目不存在"));
        }
        return ResponseEntity.ok(ApiResponse.success(track));
    }

    /**
     * Stream audio file with HTTP Range header support for seeking.
     * URL: /api/tracks/stream/{subDir}/{filename}
     * If subDir is "_", treat as root (no subdirectory).
     */
    @GetMapping("/stream/{subDir}/{filename:.+}")
    public ResponseEntity<?> streamAudio(
            @PathVariable String subDir,
            @PathVariable String filename,
            @RequestHeader(value = "Range", required = false) String rangeHeader) {
        try {
            // Normalize subDir: "_" means no subdirectory
            String effectiveSubDir = "_".equals(subDir) ? "" : subDir;

            Path basePath = Paths.get(musicBasePath).toAbsolutePath().normalize();
            Path filePath;
            if (effectiveSubDir.isEmpty()) {
                filePath = basePath.resolve(filename);
            } else {
                filePath = basePath.resolve(effectiveSubDir).resolve(filename);
            }

            filePath = filePath.normalize();

            // Security check: ensure file is within the music base path
            if (!filePath.startsWith(basePath)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(ApiResponse.error(403, "Access denied"));
            }

            if (!Files.exists(filePath) || !Files.isReadable(filePath)) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(404, "Audio file not found"));
            }

            long fileSize = Files.size(filePath);
            String contentType = getContentType(filename);

            if (rangeHeader == null || rangeHeader.isEmpty()) {
                // Full file response
                byte[] data = Files.readAllBytes(filePath);
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.parseMediaType(contentType));
                headers.setContentLength(fileSize);
                headers.set(HttpHeaders.ACCEPT_RANGES, "bytes");
                headers.set(HttpHeaders.CACHE_CONTROL, "public, max-age=3600");
                return new ResponseEntity<>(data, headers, HttpStatus.OK);
            }

            // Parse Range header (e.g., "bytes=0-1023")
            String rangeValue = rangeHeader.replace("bytes=", "");
            String[] ranges = rangeValue.split("-");
            long rangeStart = Long.parseLong(ranges[0]);
            long rangeEnd = ranges.length > 1 && !ranges[1].isEmpty()
                    ? Long.parseLong(ranges[1])
                    : fileSize - 1;

            // Clamp range end
            if (rangeEnd >= fileSize) {
                rangeEnd = fileSize - 1;
            }

            if (rangeStart >= fileSize) {
                return ResponseEntity.status(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE)
                        .header(HttpHeaders.CONTENT_RANGE, "bytes */" + fileSize)
                        .build();
            }

            long contentLength = rangeEnd - rangeStart + 1;

            // Read requested range
            byte[] data = new byte[(int) contentLength];
            try (RandomAccessFile raf = new RandomAccessFile(filePath.toFile(), "r")) {
                raf.seek(rangeStart);
                raf.readFully(data);
            }

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(contentType));
            headers.setContentLength(contentLength);
            headers.set(HttpHeaders.ACCEPT_RANGES, "bytes");
            headers.set(HttpHeaders.CONTENT_RANGE,
                    "bytes " + rangeStart + "-" + rangeEnd + "/" + fileSize);
            headers.set(HttpHeaders.CACHE_CONTROL, "public, max-age=3600");

            return new ResponseEntity<>(data, headers, HttpStatus.PARTIAL_CONTENT);

        } catch (NumberFormatException e) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error(400, "Invalid Range header format"));
        } catch (Exception e) {
            log.error("Error streaming audio: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(500, "Stream error: " + e.getMessage()));
        }
    }

    /**
     * Delete a track by ID.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteTrack(@PathVariable Long id) {
        trackService.deleteTrack(id);
        return ResponseEntity.ok(ApiResponse.success("删除成功", null));
    }

    /**
     * Determine content type from filename extension.
     */
    private String getContentType(String filename) {
        String lower = filename.toLowerCase();
        if (lower.endsWith(".mp3")) return "audio/mpeg";
        if (lower.endsWith(".wav")) return "audio/wav";
        if (lower.endsWith(".flac")) return "audio/flac";
        if (lower.endsWith(".ogg")) return "audio/ogg";
        if (lower.endsWith(".aac")) return "audio/aac";
        if (lower.endsWith(".m4a")) return "audio/mp4";
        if (lower.endsWith(".wma")) return "audio/x-ms-wma";
        if (lower.endsWith(".opus")) return "audio/opus";
        return "audio/mpeg"; // default
    }
}
