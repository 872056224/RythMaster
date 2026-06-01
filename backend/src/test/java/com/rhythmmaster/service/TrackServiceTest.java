package com.rhythmmaster.service;

import com.rhythmmaster.dao.TrackDao;
import com.rhythmmaster.entity.Track;
import com.rhythmmaster.service.impl.TrackServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TrackService Unit Tests")
class TrackServiceTest {

    @Mock
    private TrackDao trackDao;

    @InjectMocks
    private TrackServiceImpl trackService;

    private List<Track> trackList;

    @BeforeEach
    void setUp() throws Exception {
        // Set the music base path to avoid issues
        setField(trackService, "musicBasePath", "./music-test");

        trackList = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            Track track = new Track();
            track.setId((long) i);
            track.setTrackId("subdir/track" + i + ".mp3");
            track.setTitle("Test Track " + i);
            track.setAuthor("Artist " + i);
            track.setFilename("track" + i + ".mp3");
            track.setSubDir("subdir");
            track.setSize(1024L * i);
            track.setDuration(180.0 + i * 10);
            trackList.add(track);
        }
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    // ==================== List Tracks Tests ====================

    @Test
    @DisplayName("testListTracks_Paginated: returns correct page with total")
    void testListTracks_Paginated() {
        when(trackDao.findAll(0, 10)).thenReturn(trackList);
        when(trackDao.countAll()).thenReturn(5);

        Map<String, Object> result = trackService.listTracks(1, 10);

        assertThat(result).isNotNull();
        assertThat(result.get("total")).isEqualTo(5);
        assertThat(result.get("page")).isEqualTo(1);
        assertThat(result.get("pageSize")).isEqualTo(10);

        @SuppressWarnings("unchecked")
        List<Track> records = (List<Track>) result.get("records");
        assertThat(records).hasSize(5);

        verify(trackDao).findAll(0, 10);
        verify(trackDao).countAll();
    }

    // ==================== Search Tests ====================

    @Test
    @DisplayName("testSearch_ByKeyword: returns matching tracks")
    void testSearch_ByKeyword() {
        String keyword = "Artist 1";
        List<Track> filtered = Collections.singletonList(trackList.get(0));
        when(trackDao.search(keyword, 0, 10)).thenReturn(filtered);
        when(trackDao.countSearch(keyword)).thenReturn(1);

        Map<String, Object> result = trackService.searchTracks(keyword, 1, 10);

        assertThat(result.get("total")).isEqualTo(1);

        @SuppressWarnings("unchecked")
        List<Track> records = (List<Track>) result.get("records");
        assertThat(records).hasSize(1);
        assertThat(records.get(0).getAuthor()).isEqualTo("Artist 1");

        verify(trackDao).search(keyword, 0, 10);
        verify(trackDao).countSearch(keyword);
        verify(trackDao, never()).findAll(anyInt(), anyInt());
    }

    @Test
    @DisplayName("testSearch_EmptyQuery: returns all tracks")
    void testSearch_EmptyQuery() {
        when(trackDao.findAll(0, 10)).thenReturn(trackList);
        when(trackDao.countAll()).thenReturn(5);

        Map<String, Object> result = trackService.searchTracks("", 1, 10);

        assertThat(result.get("total")).isEqualTo(5);

        @SuppressWarnings("unchecked")
        List<Track> records = (List<Track>) result.get("records");
        assertThat(records).hasSize(5);

        verify(trackDao).findAll(0, 10);
        verify(trackDao).countAll();
        verify(trackDao, never()).search(anyString(), anyInt(), anyInt());
    }

    @Test
    @DisplayName("testSearch_NullKeyword: falls back to findAll")
    void testSearch_NullKeyword() {
        when(trackDao.findAll(0, 10)).thenReturn(trackList);
        when(trackDao.countAll()).thenReturn(5);

        Map<String, Object> result = trackService.searchTracks(null, 1, 10);

        assertThat(result.get("total")).isEqualTo(5);
        verify(trackDao).findAll(0, 10);
    }

    @Test
    @DisplayName("testSearch_WhitespaceKeyword: falls back to findAll")
    void testSearch_WhitespaceKeyword() {
        when(trackDao.findAll(0, 10)).thenReturn(trackList);
        when(trackDao.countAll()).thenReturn(5);

        Map<String, Object> result = trackService.searchTracks("   ", 1, 10);

        assertThat(result.get("total")).isEqualTo(5);
        verify(trackDao).findAll(0, 10);
    }

    // ==================== Scan Directory Tests ====================

    @Test
    @DisplayName("testScan_NewDirectory: discovers MP3 files")
    void testScan_NewDirectory(@TempDir Path tempDir) throws IOException {
        // Create test MP3 files in the temp directory
        Path subDir = tempDir.resolve("album1");
        Files.createDirectory(subDir);
        Files.createFile(subDir.resolve("song1.mp3"));
        Files.createFile(subDir.resolve("song2.mp3"));
        Files.createFile(tempDir.resolve("bonus.mp3"));
        // Create a non-audio file that should be ignored
        Files.createFile(tempDir.resolve("cover.jpg"));

        when(trackDao.deleteAll()).thenReturn(0);
        when(trackDao.insertTrack(any(Track.class))).thenReturn(1);

        Map<String, Object> result = trackService.scanDirectory(tempDir.toString());

        assertThat(result).isNotNull();
        assertThat(result.get("scanned")).isEqualTo(3);

        @SuppressWarnings("unchecked")
        List<Track> tracks = (List<Track>) result.get("tracks");
        assertThat(tracks).hasSize(3);
        // All tracks should have their trackId set
        tracks.forEach(t -> assertThat(t.getTrackId()).isNotEmpty());
        tracks.forEach(t -> assertThat(t.getFilename()).isNotNull());

        verify(trackDao).deleteAll();
        verify(trackDao, times(3)).insertTrack(any(Track.class));
    }

    @Test
    @DisplayName("testScan_EmptyDirectory: returns zero scanned")
    void testScan_EmptyDirectory(@TempDir Path tempDir) {
        when(trackDao.deleteAll()).thenReturn(0);

        Map<String, Object> result = trackService.scanDirectory(tempDir.toString());

        assertThat(result.get("scanned")).isEqualTo(0);
        verify(trackDao).deleteAll();
        verify(trackDao, never()).insertTrack(any(Track.class));
    }

    @Test
    @DisplayName("testScan_NonExistentDirectory: returns error message")
    void testScan_NonExistentDirectory() {
        Map<String, Object> result = trackService.scanDirectory("/nonexistent/path/12345");

        assertThat(result.get("scanned")).isEqualTo(0);
        assertThat(result.get("message")).asString().contains("not found");
    }

    @Test
    @DisplayName("testScan_NullBasePath: uses default musicBasePath")
    void testScan_NullBasePath(@TempDir Path tempDir) throws Exception {
        setField(trackService, "musicBasePath", tempDir.toString());
        when(trackDao.deleteAll()).thenReturn(0);

        Map<String, Object> result = trackService.scanDirectory(null);

        assertThat(result.get("scanned")).isEqualTo(0);
        verify(trackDao).deleteAll();
    }

    // ==================== Get Track Tests ====================

    @Test
    @DisplayName("testGetTrackBySubDirAndFilename: returns correct track")
    void testGetTrackBySubDirAndFilename() {
        Track expected = trackList.get(0);
        when(trackDao.findByTrackId("subdir/track1.mp3")).thenReturn(expected);

        Track result = trackService.getTrackBySubDirAndFilename("subdir", "track1.mp3");

        assertThat(result).isNotNull();
        assertThat(result.getTrackId()).isEqualTo("subdir/track1.mp3");
        assertThat(result.getTitle()).isEqualTo("Test Track 1");

        verify(trackDao).findByTrackId("subdir/track1.mp3");
    }

    @Test
    @DisplayName("testGetTrackBySubDirAndFilename_NoSubDir")
    void testGetTrackBySubDirAndFilename_NoSubDir() {
        Track expected = trackList.get(1);
        expected.setTrackId("track2.mp3");
        when(trackDao.findByTrackId("track2.mp3")).thenReturn(expected);

        Track result = trackService.getTrackBySubDirAndFilename(null, "track2.mp3");

        assertThat(result).isNotNull();
        verify(trackDao).findByTrackId("track2.mp3");
    }

    // ==================== Delete Track Tests ====================

    @Test
    @DisplayName("testDeleteTrack_Success")
    void testDeleteTrack_Success() {
        when(trackDao.deleteTrack(1L)).thenReturn(1);

        assertThatNoException().isThrownBy(() -> trackService.deleteTrack(1L));

        verify(trackDao).deleteTrack(1L);
    }

    @Test
    @DisplayName("testSearchTracksSimple: returns limited results")
    void testSearchTracksSimple() {
        String keyword = "Artist";
        when(trackDao.search(keyword, 0, 5)).thenReturn(trackList.subList(0, 5));

        List<Track> result = trackService.searchTracksSimple(keyword, 5);

        assertThat(result).hasSize(5);
        verify(trackDao).search(keyword, 0, 5);
    }
}
