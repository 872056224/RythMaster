package com.rhythmmaster.controller;

import com.rhythmmaster.dao.BiliSavedDao;
import com.rhythmmaster.entity.BiliSaved;
import com.rhythmmaster.entity.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/bili-saved")
@RequiredArgsConstructor
public class BiliSavedController {

    private final BiliSavedDao biliSavedDao;

    /**
     * List saved B站 tracks.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "100") int pageSize) {
        int offset = (page - 1) * pageSize;
        List<BiliSaved> tracks = biliSavedDao.findAll(offset, pageSize);
        int total = biliSavedDao.countAll();

        Map<String, Object> result = new HashMap<>();
        result.put("records", tracks);
        result.put("total", total);
        result.put("page", page);
        result.put("pageSize", pageSize);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Save a B站 track.
     */
    @PostMapping
    @Transactional
    public ResponseEntity<ApiResponse<BiliSaved>> save(@RequestBody Map<String, Object> body) {
        String bvid = (String) body.get("bvid");
        if (bvid == null || bvid.isBlank()) {
            return ResponseEntity.ok(ApiResponse.error(400, "bvid不能为空"));
        }

        // Check duplicate
        BiliSaved existing = biliSavedDao.findByBvid(bvid);
        if (existing != null) {
            return ResponseEntity.ok(ApiResponse.success(existing));
        }

        BiliSaved track = new BiliSaved();
        track.setBvid(bvid);
        track.setTitle((String) body.getOrDefault("title", "B站视频"));
        track.setAuthor((String) body.getOrDefault("author", ""));

        Object dur = body.get("duration");
        if (dur instanceof Number) {
            track.setDuration(((Number) dur).doubleValue());
        } else if (dur instanceof String) {
            try { track.setDuration(Double.parseDouble((String) dur)); } catch (NumberFormatException e) { track.setDuration(0.0); }
        } else {
            track.setDuration(0.0);
        }

        track.setPic((String) body.getOrDefault("pic", ""));

        biliSavedDao.insert(track);
        log.info("Saved B站 track: {} - {}", bvid, track.getTitle());
        return ResponseEntity.ok(ApiResponse.success(track));
    }

    /**
     * Delete a saved B站 track.
     */
    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        biliSavedDao.deleteById(id);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
