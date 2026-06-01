package com.rhythmmaster.service;

import com.rhythmmaster.entity.Track;

import java.util.List;
import java.util.Map;

public interface TrackService {
    Map<String, Object> listTracks(int page, int pageSize);
    Map<String, Object> searchTracks(String keyword, int page, int pageSize);
    List<Track> searchTracksSimple(String keyword, int limit);
    Map<String, Object> scanDirectory(String basePath);
    Track getTrackById(String trackId);
    Track getTrackBySubDirAndFilename(String subDir, String filename);
    List<String> getAllTrackTitles();
    void deleteTrack(Long id);
}
