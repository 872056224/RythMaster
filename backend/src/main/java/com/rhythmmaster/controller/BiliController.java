package com.rhythmmaster.controller;

import com.rhythmmaster.entity.dto.ApiResponse;
import com.rhythmmaster.service.BiliService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/bili")
@RequiredArgsConstructor
public class BiliController {

    private final BiliService biliService;

    /**
     * Search B站 videos by keyword.
     * GET /api/bili/search?keyword=xxx&page=1
     */
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<Map<String, Object>>> search(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "1") int page) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return ResponseEntity.ok(ApiResponse.error(400, "关键词不能为空"));
        }
        log.info("B站搜索: keyword={}, page={}", keyword, page);
        Map<String, Object> result = biliService.searchVideos(keyword.trim(), page);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Get B站 video info by BV号.
     * GET /api/bili/video?bvid=xxx
     */
    @GetMapping("/video")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getVideoInfo(
            @RequestParam String bvid) {
        if (bvid == null || bvid.trim().isEmpty()) {
            return ResponseEntity.ok(ApiResponse.error(400, "BV号不能为空"));
        }
        log.info("获取B站视频信息: bvid={}", bvid);
        Map<String, Object> result = biliService.getVideoInfo(bvid.trim());
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Get B站 danmaku (弹幕) for a video by BV号.
     * GET /api/bili/danmaku?bvid=xxx
     */
    @GetMapping("/danmaku")
    public ResponseEntity<ApiResponse<List<Map<String, String>>>> getDanmaku(
            @RequestParam String bvid) {
        if (bvid == null || bvid.trim().isEmpty()) {
            return ResponseEntity.ok(ApiResponse.error(400, "BV号不能为空"));
        }
        log.info("获取B站弹幕: bvid={}", bvid);
        List<Map<String, String>> danmaku = biliService.getDanmaku(bvid.trim());
        return ResponseEntity.ok(ApiResponse.success(danmaku));
    }

    /**
     * Proxy B站 audio stream for direct playback.
     * GET /api/bili/stream/{bvid}
     */
    @GetMapping("/stream/{bvid}")
    public void streamAudio(@PathVariable String bvid,
                            HttpServletRequest request,
                            HttpServletResponse response) {
        try {
            String audioUrl = biliService.getAudioStreamUrl(bvid);
            if (audioUrl == null) {
                response.setStatus(404);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"error\":\"无法获取音频流\"}");
                return;
            }

            URL url = new URL(audioUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36");
            conn.setRequestProperty("Referer", "https://www.bilibili.com/video/" + bvid);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(30000);

            // Forward Range header for seeking
            String rangeHeader = request.getHeader("Range");
            if (rangeHeader != null) {
                conn.setRequestProperty("Range", rangeHeader);
            }

            int status = conn.getResponseCode();
            response.setStatus(status);
            response.setContentType("audio/mpeg");
            response.setHeader("Accept-Ranges", "bytes");

            String contentLength = conn.getHeaderField("Content-Length");
            if (contentLength != null) {
                response.setHeader("Content-Length", contentLength);
            }
            String contentRange = conn.getHeaderField("Content-Range");
            if (contentRange != null) {
                response.setHeader("Content-Range", contentRange);
            }

            InputStream is = (status >= 200 && status < 300) ? conn.getInputStream() : conn.getErrorStream();
            OutputStream os = response.getOutputStream();
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = is.read(buffer)) != -1) {
                os.write(buffer, 0, bytesRead);
            }
            os.flush();
            is.close();
            conn.disconnect();
        } catch (Exception e) {
            log.error("B站音频代理异常: bvid={}", bvid, e);
            try {
                response.setStatus(500);
                response.getWriter().write("{\"error\":\"音频代理失败\"}");
            } catch (Exception ignored) {}
        }
    }
}
