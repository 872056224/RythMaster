package com.rhythmmaster.service.impl;

import com.rhythmmaster.dao.TrackDao;
import com.rhythmmaster.entity.Track;
import com.rhythmmaster.service.TrackService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TrackServiceImpl implements TrackService {

    private final TrackDao trackDao;

    @Value("${rhythm.music-base-path:./music}")
    private String musicBasePath;

    @Override
    public Map<String, Object> listTracks(int page, int pageSize) {
        int offset = (page - 1) * pageSize;
        List<Track> tracks = trackDao.findAll(offset, pageSize);
        int total = trackDao.countAll();

        Map<String, Object> result = new HashMap<>();
        result.put("total", total);
        result.put("page", page);
        result.put("pageSize", pageSize);
        result.put("records", tracks);
        return result;
    }

    @Override
    public Map<String, Object> searchTracks(String keyword, int page, int pageSize) {
        int offset = (page - 1) * pageSize;
        List<Track> tracks;
        int total;

        if (keyword != null && !keyword.trim().isEmpty()) {
            tracks = trackDao.search(keyword.trim(), offset, pageSize);
            total = trackDao.countSearch(keyword.trim());
        } else {
            tracks = trackDao.findAll(offset, pageSize);
            total = trackDao.countAll();
        }

        Map<String, Object> result = new HashMap<>();
        result.put("total", total);
        result.put("page", page);
        result.put("pageSize", pageSize);
        result.put("records", tracks);
        return result;
    }

    @Override
    public List<Track> searchTracksSimple(String keyword, int limit) {
        return trackDao.search(keyword, 0, limit);
    }

    @Override
    @Transactional
    public Map<String, Object> scanDirectory(String basePath) {
        String scanPath = (basePath != null && !basePath.isEmpty()) ? basePath : musicBasePath;
        Path rootPath = Paths.get(scanPath).toAbsolutePath().normalize();

        if (!Files.exists(rootPath) || !Files.isDirectory(rootPath)) {
            log.warn("Scan directory does not exist or is not a directory: {}", rootPath);
            Map<String, Object> result = new HashMap<>();
            result.put("scanned", 0);
            result.put("message", "Directory not found: " + rootPath);
            return result;
        }

        // Clear existing tracks (fresh scan)
        trackDao.deleteAll();

        List<Track> tracks = new ArrayList<>();
        try {
            Files.walkFileTree(rootPath, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    String fileName = file.getFileName().toString().toLowerCase();
                    if (isAudioFile(fileName)) {
                        try {
                            Track track = buildTrackFromFile(rootPath, file, attrs);
                            tracks.add(track);
                            trackDao.insertTrack(track);
                        } catch (Exception e) {
                            log.error("Error processing file: {}", file, e);
                        }
                    }
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            log.error("Error scanning directory", e);
            throw new RuntimeException("Error scanning directory: " + e.getMessage());
        }

        log.info("Scanned {} audio files from {}", tracks.size(), rootPath);
        Map<String, Object> result = new HashMap<>();
        result.put("scanned", tracks.size());
        result.put("tracks", tracks);
        result.put("message", "Successfully scanned " + tracks.size() + " tracks");
        return result;
    }

    @Override
    public Track getTrackById(String trackId) {
        return trackDao.findByTrackId(trackId);
    }

    @Override
    public Track getTrackBySubDirAndFilename(String subDir, String filename) {
        // Build trackId: subDir/filename
        String trackId = (subDir != null && !subDir.isEmpty()) ? subDir + "/" + filename : filename;
        return trackDao.findByTrackId(trackId);
    }

    @Override
    @Transactional
    public void deleteTrack(Long id) {
        trackDao.deleteTrack(id);
    }

    @Override
    public List<String> getAllTrackTitles() {
        List<Track> tracks = trackDao.findAll(0, 500);
        return tracks.stream()
                .map(t -> t.getTitle() + (t.getAuthor() != null && !t.getAuthor().isEmpty() && !"Unknown".equals(t.getAuthor())
                        ? " - " + t.getAuthor() : ""))
                .collect(Collectors.toList());
    }

    private boolean isAudioFile(String fileName) {
        String[] audioExtensions = {".mp3", ".wav", ".flac", ".ogg", ".aac", ".m4a", ".wma", ".opus"};
        for (String ext : audioExtensions) {
            if (fileName.endsWith(ext)) return true;
        }
        return false;
    }

    private Track buildTrackFromFile(Path rootPath, Path file, BasicFileAttributes attrs) {
        Path relativePath = rootPath.relativize(file);
        String subDir = "";
        String filename = file.getFileName().toString();

        if (relativePath.getNameCount() > 1) {
            subDir = relativePath.getParent().toString().replace("\\", "/");
        }

        String trackId = subDir.isEmpty() ? filename : subDir + "/" + filename;

        // Derive title from filename (remove extension)
        String title = filename;
        int lastDot = filename.lastIndexOf('.');
        if (lastDot > 0) {
            title = filename.substring(0, lastDot);
        }

        Track track = new Track();
        track.setTrackId(trackId);
        track.setTitle(title);
        track.setAuthor("Unknown");
        track.setDateStr("");
        track.setFilename(filename);
        track.setSubDir(subDir);
        track.setSize(attrs.size());
        track.setUrl("/api/tracks/stream/" + (subDir.isEmpty() ? "_" : subDir) + "/" + filename);
        track.setDuration(0.0);

        return track;
    }
}
