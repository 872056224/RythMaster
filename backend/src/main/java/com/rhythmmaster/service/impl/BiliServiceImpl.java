package com.rhythmmaster.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rhythmmaster.service.BiliService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

@Slf4j
@Service
public class BiliServiceImpl implements BiliService {

    // WBI signing constants (ported from AuraPlayer app/lib/bili.ts)
    private static final int[] MIXIN_KEY_ENC_TAB = {
            46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35,
            27, 43, 5, 49, 33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13,
            37, 48, 7, 16, 24, 55, 40, 61, 26, 17, 0, 1, 60, 51, 30, 4,
            22, 25, 54, 21, 56, 59, 6, 63, 57, 62, 11, 36, 20, 34, 44, 52
    };

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    @Value("${bilibili.sessdata:}")
    private String sessdata;

    // WBI key cache
    private String cachedImgKey;
    private String cachedSubKey;
    private Instant cacheExpiry = Instant.EPOCH;
    private String cachedBuvid3;

    private String buildCookieHeader() {
        StringBuilder cookie = new StringBuilder();
        if (cachedBuvid3 != null && !cachedBuvid3.isEmpty()) {
            cookie.append("buvid3=").append(cachedBuvid3);
        }
        // SESSDATA only for authenticated APIs (danmaku, video info), NOT for search
        return cookie.toString();
    }

    private String buildCookieHeaderWithSessdata() {
        StringBuilder cookie = new StringBuilder(buildCookieHeader());
        if (sessdata != null && !sessdata.isEmpty()) {
            if (cookie.length() > 0) cookie.append("; ");
            cookie.append("SESSDATA=").append(sessdata);
        }
        return cookie.toString();
    }

    private static final String BILI_NAV_URL = "https://api.bilibili.com/x/web-interface/nav";
    private static final String BILI_SEARCH_URL = "https://api.bilibili.com/x/web-interface/search/type";
    private static final String BILI_VIEW_URL = "https://api.bilibili.com/x/web-interface/view";
    private static final String BILI_DANMAKU_URL = "https://api.bilibili.com/x/v1/dm/list.so";
    private static final String BILI_HOME_URL = "https://www.bilibili.com";
    private static final String UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";

    public BiliServiceImpl() {
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        this.objectMapper = new ObjectMapper();
    }

    private HttpRequest.Builder addCommonHeaders(HttpRequest.Builder builder, String referer) {
        return builder
                .header("User-Agent", UA)
                .header("Accept", "application/json, text/plain, */*")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .header("Origin", "https://www.bilibili.com")
                .header("Referer", referer != null ? referer : "https://www.bilibili.com/");
    }

    // ==================== Public API Methods ====================

    @Override
    public Map<String, Object> searchVideos(String keyword, int page) {
        try {
            ensureBuvid3();

            Map<String, Object> params = new LinkedHashMap<>();
            params.put("keyword", keyword);
            params.put("search_type", "video");
            params.put("page", page);
            params.put("order", "totalrank");
            params.put("page_size", 20);

            String queryString = buildQueryString(params);
            String url = BILI_SEARCH_URL + "?" + queryString;
            log.info("B站搜索URL: {}", url);

            java.net.URL obj = new java.net.URL(url);
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) obj.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", UA);
            conn.setRequestProperty("Accept", "application/json, text/plain, */*");
            conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8");
            conn.setRequestProperty("Origin", "https://www.bilibili.com");
            conn.setRequestProperty("Referer", "https://www.bilibili.com/");
            String c = buildCookieHeader();
            if (!c.isEmpty()) conn.setRequestProperty("Cookie", c);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);

            int status = conn.getResponseCode();
            java.io.InputStream is = (status >= 200 && status < 300) ? conn.getInputStream() : conn.getErrorStream();
            byte[] bytes = is.readAllBytes();
            String body = new String(bytes, "UTF-8");
            conn.disconnect();

            if (status == 200) {
                if (body.startsWith("<")) {
                    log.warn("B站搜索返回HTML: {}", body.substring(0, Math.min(200, body.length())));
                    return errorResult("B站API需要有效登录凭证");
                }
                JsonNode root = objectMapper.readTree(body);
                int code = root.path("code").asInt();
                if (code == 0) {
                    JsonNode dataNode = root.path("data");
                    JsonNode resultNode = dataNode.path("result");
                    int total = dataNode.path("numResults").asInt();

                    List<Map<String, Object>> videos = new ArrayList<>();
                    for (JsonNode node : resultNode) {
                        Map<String, Object> video = new LinkedHashMap<>();
                        video.put("bvid", node.path("bvid").asText());
                        video.put("title", node.path("title").asText()
                                .replaceAll("<[^>]+>", ""));
                        video.put("author", node.path("author").asText());
                        video.put("duration", parseDuration(node.path("duration").asText()));
                        video.put("play", node.path("play").asInt());
                        video.put("description", node.path("description").asText());
                        video.put("pic", "https:" + node.path("pic").asText());
                        video.put("arcurl", node.path("arcurl").asText());
                        videos.add(video);
                    }

                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("videos", videos);
                    result.put("total", total);
                    result.put("page", page);
                    result.put("keyword", keyword);
                    return result;
                } else {
                    String msg = root.path("message").asText();
                    log.warn("B站搜索API返回错误: code={}, message={}", code, msg);
                    return errorResult("B站API错误: " + msg);
                }
            } else {
                log.warn("B站搜索请求失败: status={}", status);
                return errorResult("请求失败: HTTP " + status);
            }
        } catch (Exception e) {
            log.error("B站搜索异常", e);
            return errorResult("搜索异常: " + e.getMessage());
        }
    }

    @Override
    public Map<String, Object> getVideoInfo(String bvid) {
        try {
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("bvid", bvid);

            ensureWbiKeys();
            ensureBuvid3();
            Map<String, Object> signedParams = signParams(params);
            String queryString = buildQueryString(signedParams);
            String url = BILI_VIEW_URL + "?" + queryString;

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .header("Referer", "https://www.bilibili.com/video/" + bvid)
                    .header("Cookie", buildCookieHeader())
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonNode root = objectMapper.readTree(response.body());
                int code = root.path("code").asInt();
                if (code == 0) {
                    JsonNode dataNode = root.path("data");
                    long cid = dataNode.path("cid").asLong();
                    String title = dataNode.path("title").asText();

                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("bvid", bvid);
                    result.put("cid", cid);
                    result.put("title", title);
                    result.put("code", 0);
                    return result;
                } else {
                    String msg = root.path("message").asText();
                    log.warn("获取视频信息失败: bvid={}, message={}", bvid, msg);
                }
            }
            return errorResult("获取视频信息失败");
        } catch (Exception e) {
            log.error("获取视频信息异常: bvid={}", bvid, e);
            return errorResult("获取视频信息异常: " + e.getMessage());
        }
    }

    @Override
    public List<Map<String, String>> getDanmaku(String bvid) {
        List<Map<String, String>> danmakuList = new ArrayList<>();
        try {
            Map<String, Object> videoInfo = getVideoInfo(bvid);
            Object cidObj = videoInfo.get("cid");

            if (cidObj == null) {
                log.warn("无法获取视频CID: bvid={}", bvid);
                return danmakuList;
            }

            long cid = ((Number) cidObj).longValue();
            String url = BILI_DANMAKU_URL + "?oid=" + cid;

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .header("Referer", "https://www.bilibili.com/video/" + bvid)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                // Parse XML danmaku
                Document doc = DocumentBuilderFactory.newInstance()
                        .newDocumentBuilder()
                        .parse(new ByteArrayInputStream(response.body().getBytes(StandardCharsets.UTF_8)));

                NodeList dNodes = doc.getElementsByTagName("d");
                for (int i = 0; i < dNodes.getLength(); i++) {
                    org.w3c.dom.Element element = (org.w3c.dom.Element) dNodes.item(i);
                    String pAttr = element.getAttribute("p");
                    String text = element.getTextContent();

                    // Parse p attribute: time,mode,size,color,timestamp,pool,author,subId
                    String[] pParts = pAttr.split(",");
                    Map<String, String> danmaku = new LinkedHashMap<>();
                    danmaku.put("text", text);
                    danmaku.put("time", pParts.length > 0 ? pParts[0] : "0");
                    danmaku.put("mode", pParts.length > 1 ? pParts[1] : "1");
                    danmaku.put("size", pParts.length > 2 ? pParts[2] : "25");
                    // Convert decimal color to CSS hex (e.g., 16777215 -> #ffffff)
                    // Ported from AuraPlayer: #${parseInt(attrs[3]).toString(16).padStart(6, "0")}
                    String rawColor = pParts.length > 3 ? pParts[3] : "16777215";
                    try {
                        int decimalColor = Integer.parseInt(rawColor);
                        String hexColor = String.format("%06x", decimalColor);
                        danmaku.put("color", "#" + hexColor);
                    } catch (NumberFormatException e) {
                        danmaku.put("color", "#ffffff");
                    }

                    danmakuList.add(danmaku);
                }
            }
        } catch (Exception e) {
            log.error("获取弹幕异常: bvid={}", bvid, e);
        }
        return danmakuList;
    }

    @Override
    public String getAudioStreamUrl(String bvid) {
        try {
            Map<String, Object> videoInfo = getVideoInfo(bvid);
            Object cidObj = videoInfo.get("cid");
            if (cidObj == null) {
                log.warn("无法获取视频CID: bvid={}", bvid);
                return null;
            }
            long cid = ((Number) cidObj).longValue();

            ensureBuvid3();
            String playUrl = "https://api.bilibili.com/x/player/wbi/playurl?bvid=" + bvid
                    + "&cid=" + cid + "&fnver=0&fnval=4048&fourk=1";

            java.net.URL obj = new java.net.URL(playUrl);
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) obj.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", UA);
            conn.setRequestProperty("Accept", "application/json, text/plain, */*");
            conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8");
            conn.setRequestProperty("Origin", "https://www.bilibili.com");
            conn.setRequestProperty("Referer", "https://www.bilibili.com/video/" + bvid);
            String c = buildCookieHeader();
            if (!c.isEmpty()) conn.setRequestProperty("Cookie", c);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);

            int status = conn.getResponseCode();
            java.io.InputStream is = (status == 200) ? conn.getInputStream() : conn.getErrorStream();
            String body = new String(is.readAllBytes(), "UTF-8");
            conn.disconnect();

            if (status == 200 && !body.startsWith("<")) {
                JsonNode root = objectMapper.readTree(body);
                JsonNode dash = root.path("data").path("dash");
                if (!dash.isMissingNode()) {
                    JsonNode audio = dash.path("audio");
                    if (audio.isArray() && audio.size() > 0) {
                        // Return highest quality audio URL
                        return audio.get(0).path("baseUrl").asText();
                    }
                }
            }
            log.warn("获取B站音频流失败: bvid={}, status={}", bvid, status);
        } catch (Exception e) {
            log.error("获取B站音频流异常: bvid={}", bvid, e);
        }
        return null;
    }

    // ==================== WBI Signing (ported from AuraPlayer) ====================

    /**
     * Get mixin key from combined imgKey + subKey.
     * Ported from AuraPlayer app/lib/bili.ts getMixinKey().
     */
    private String getMixinKey(String imgKey, String subKey) {
        String combined = imgKey + subKey;
        StringBuilder temp = new StringBuilder();
        for (int n : MIXIN_KEY_ENC_TAB) {
            if (n < combined.length()) {
                temp.append(combined.charAt(n));
            }
        }
        return temp.substring(0, Math.min(32, temp.length()));
    }

    /**
     * Sign parameters with WBI signing.
     * Ported from AuraPlayer app/lib/bili.ts signParams().
     */
    private Map<String, Object> signParams(Map<String, Object> params) {
        String mixinKey = getMixinKey(cachedImgKey, cachedSubKey);

        Map<String, Object> signed = new LinkedHashMap<>(params);
        signed.put("wts", System.currentTimeMillis() / 1000);

        // Sort keys alphabetically
        List<String> keys = new ArrayList<>(signed.keySet());
        Collections.sort(keys);

        // Build query string (URL encoded)
        StringBuilder queryBuilder = new StringBuilder();
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            if (i > 0) queryBuilder.append("&");
            queryBuilder.append(key).append("=").append(URLEncoder.encode(
                    String.valueOf(signed.get(key)), StandardCharsets.UTF_8));
        }
        String query = queryBuilder.toString();

        // MD5(query + mixinKey)
        String wbiSign = md5(query + mixinKey);
        signed.put("w_rid", wbiSign);

        return signed;
    }

    /**
     * Build URL query string from params map.
     */
    private String buildQueryString(Map<String, Object> params) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            if (!first) sb.append("&");
            sb.append(entry.getKey()).append("=")
                    .append(URLEncoder.encode(String.valueOf(entry.getValue()), StandardCharsets.UTF_8));
            first = false;
        }
        return sb.toString();
    }

    /**
     * Fetch WBI keys from B站 nav API.
     * Ported from AuraPlayer app/lib/bili.ts getWbiKeys().
     * Caches results for 12 hours.
     */
    private synchronized void ensureWbiKeys() {
        if (Instant.now().isBefore(cacheExpiry) && cachedImgKey != null && cachedSubKey != null) {
            return;
        }

        try {
            HttpRequest request = addCommonHeaders(HttpRequest.newBuilder(), "https://www.bilibili.com")
                    .uri(URI.create(BILI_NAV_URL))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonNode root = objectMapper.readTree(response.body());
                JsonNode wbiImg = root.path("data").path("wbi_img");

                String imgUrl = wbiImg.path("img_url").asText();
                String subUrl = wbiImg.path("sub_url").asText();

                // Extract the key portion from URL (filename without extension)
                // e.g., https://.../7e6b8f...png -> 7e6b8f...
                cachedImgKey = extractKeyFromUrl(imgUrl);
                cachedSubKey = extractKeyFromUrl(subUrl);
                cacheExpiry = Instant.now().plus(Duration.ofHours(12));

                log.info("WBI keys cached: imgKey={}..., subKey={}..., expires={}",
                        cachedImgKey.substring(0, Math.min(8, cachedImgKey.length())),
                        cachedSubKey.substring(0, Math.min(8, cachedSubKey.length())),
                        cacheExpiry);
            } else {
                log.warn("Failed to fetch WBI keys: HTTP {}", response.statusCode());
            }
        } catch (Exception e) {
            log.error("Failed to fetch WBI keys", e);
        }
    }

    /**
     * Extract key from WBI image URL.
     * e.g., https://i0.hdslb.com/bfs/wbi/7e6b8f...png -> 7e6b8f...
     */
    private String extractKeyFromUrl(String url) {
        // Get the filename without extension from the URL path
        String[] parts = url.split("/");
        String lastPart = parts[parts.length - 1];
        int dotIndex = lastPart.lastIndexOf('.');
        if (dotIndex > 0) {
            return lastPart.substring(0, dotIndex);
        }
        return lastPart;
    }

    /**
     * Ensure we have a buvid3 cookie.
     * Ported from AuraPlayer app/lib/bili.ts ensureBuvid3().
     */
    private void ensureBuvid3() {
        if (cachedBuvid3 != null && !cachedBuvid3.isEmpty()) {
            return;
        }

        try {
            HttpRequest request = addCommonHeaders(HttpRequest.newBuilder(), "https://www.bilibili.com")
                    .uri(URI.create(BILI_HOME_URL))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            // Extract buvid3 from Set-Cookie header
            List<String> setCookieHeaders = response.headers().allValues("set-cookie");
            for (String cookieHeader : setCookieHeaders) {
                if (cookieHeader.contains("buvid3=")) {
                    // e.g., buvid3=XXXX-XXXX-XXXX; path=/; domain=.bilibili.com
                    String[] parts = cookieHeader.split(";");
                    for (String part : parts) {
                        part = part.trim();
                        if (part.startsWith("buvid3=")) {
                            cachedBuvid3 = part.substring("buvid3=".length());
                            log.info("Got buvid3: {}", cachedBuvid3);
                            break;
                        }
                    }
                    break;
                }
            }

            if (cachedBuvid3 == null) {
                // Generate a fallback buvid3 matching B站 format (AuraPlayer: `${crypto.randomUUID()}infoc`)
                cachedBuvid3 = UUID.randomUUID().toString().replace("-", "") + "infoc";
                log.warn("Failed to extract buvid3, using fallback: {}", cachedBuvid3);
            }
        } catch (Exception e) {
            cachedBuvid3 = UUID.randomUUID().toString().replace("-", "") + "infoc";
            log.warn("Failed to fetch buvid3, using fallback", e);
        }
    }

    // ==================== Utility Methods ====================

    /**
     * Compute MD5 hash.
     */
    private String md5(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            BigInteger bigInt = new BigInteger(1, digest);
            return String.format("%032x", bigInt);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("MD5 not available", e);
        }
    }

    /**
     * Parse B站 duration string (mm:ss or hh:mm:ss) to seconds.
     */
    private double parseDuration(String duration) {
        if (duration == null || duration.isEmpty()) return 0;
        String[] parts = duration.split(":");
        if (parts.length == 2) {
            return Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
        } else if (parts.length == 3) {
            return Integer.parseInt(parts[0]) * 3600 + Integer.parseInt(parts[1]) * 60 + Integer.parseInt(parts[2]);
        }
        return 0;
    }

    /**
     * Create error result map.
     */
    private Map<String, Object> errorResult(String message) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("videos", List.of());
        result.put("total", 0);
        result.put("page", 1);
        result.put("error", message);
        return result;
    }
}
