package com.rhythmmaster.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rhythmmaster.entity.Track;
import com.rhythmmaster.service.BiliService;
import com.rhythmmaster.service.ChatService;
import com.rhythmmaster.service.TrackService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@Service
public class ChatServiceImpl implements ChatService {

    @Value("${ai.deepseek.api-key:}")
    private String deepseekApiKey;

    @Value("${ai.deepseek.api-url:https://api.deepseek.com/v1/chat/completions}")
    private String deepseekApiUrl;

    @Value("${ai.deepseek.model:deepseek-chat}")
    private String deepseekModel;

    private final TrackService trackService;
    private final BiliService biliService;
    private final ObjectMapper objectMapper;

    private final ExecutorService chatExecutor = Executors.newFixedThreadPool(10);
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    public ChatServiceImpl(TrackService trackService, BiliService biliService, ObjectMapper objectMapper) {
        this.trackService = trackService;
        this.biliService = biliService;
        this.objectMapper = objectMapper;
    }

    // ==================== Public API ====================

    @Override
    public SseEmitter chat(String message, String mode, List<Map<String, Object>> history) {
        SseEmitter emitter = new SseEmitter(300000L);

        chatExecutor.execute(() -> {
            try {
                if (deepseekApiKey == null || deepseekApiKey.isEmpty()) {
                    fallbackKeywordChat(emitter, message, mode);
                } else {
                    deepseekChat(emitter, message, mode, history);
                }
            } catch (Exception e) {
                log.error("Chat processing error", e);
                try {
                    sendEvent(emitter, "error", "{\"error\": \"" + escapeJson(e.getMessage()) + "\"}");
                    emitter.complete();
                } catch (IOException ex) {
                    log.error("Failed to send error event", ex);
                }
            }
        });

        return emitter;
    }

    // ==================== Three-Phase Chat: LLM → Search → Reply ====================

    private void deepseekChat(SseEmitter emitter, String message, String mode,
                              List<Map<String, Object>> history) throws IOException {
        sendEvent(emitter, "status", "{\"status\": \"thinking\"}");

        boolean isCloud = "cloud".equals(mode);

        // === Phase 1: LLM extracts precise song name + artist ===
        String searchQuery = extractSongQuery(message, isCloud);
        log.info("LLM extracted search query: {}", searchQuery);

        // === Phase 2: Search ===
        List<Map<String, Object>> searchResults = null;
        int searchTotal = 0;
        String searchSource = "";

        if (isCloud) {
            sendEvent(emitter, "status",
                    "{\"status\": \"processing\", \"message\": \"正在B站搜索: " + escapeJson(searchQuery) + "...\"}");
            searchResults = searchBili(searchQuery);
            searchTotal = searchResults != null ? searchResults.size() : 0;
            searchSource = "B站";
        } else {
            sendEvent(emitter, "status",
                    "{\"status\": \"processing\", \"message\": \"正在本地搜索: " + escapeJson(searchQuery) + "...\"}");
            List<Track> tracks = trackService.searchTracksSimple(searchQuery, 3);
            if (tracks != null && !tracks.isEmpty()) {
                searchResults = new ArrayList<>();
                for (Track t : tracks) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", String.valueOf(t.getId()));
                    m.put("title", t.getTitle());
                    m.put("author", t.getAuthor() != null ? t.getAuthor() : "");
                    m.put("duration", String.valueOf(t.getDuration()));
                    m.put("url", t.getUrl() != null ? t.getUrl() : "");
                    searchResults.add(m);
                }
                searchTotal = searchResults.size();
                searchSource = "本地曲库";
            } else {
                log.info("Local search returned 0 results, falling back to B站: {}", searchQuery);
                sendEvent(emitter, "status",
                        "{\"status\": \"processing\", \"message\": \"本地未找到，正在B站搜索: " + escapeJson(searchQuery) + "...\"}");
                searchResults = searchBili(searchQuery);
                searchTotal = searchResults != null ? searchResults.size() : 0;
                searchSource = "B站";
            }
        }

        // === Phase 3: Streaming Chat Response ===
        sendEvent(emitter, "status", "{\"status\": \"streaming\"}");

        try {
            streamChatResponse(emitter, message, mode, history, searchQuery, searchResults, searchTotal, searchSource);
        } catch (Exception e) {
            log.error("Stream chat response failed", e);
            String fallback = buildFallbackReply(searchQuery, searchResults, searchTotal, searchSource);
            sendEvent(emitter, "output", "{\"type\":\"assistant\",\"text\":\"" + escapeJson(fallback) + "\"}");
        }

        // === Phase 4: Append track search results ===
        if (searchResults != null && !searchResults.isEmpty()) {
            String jsonTracks = objectMapper.writeValueAsString(searchResults);
            sendEvent(emitter, "output",
                    "{\"type\":\"assistant\",\"text\":\"" +
                    escapeJson("\n\n```tracks\n" + jsonTracks + "\n```") + "\"}");
        }

        sendEvent(emitter, "done", "{}");
        emitter.complete();
    }

    // ==================== Phase 1: LLM Song Name Extraction ====================

    /**
     * Use LLM to extract a clean "songName artistName" search query from the user message.
     * Uses a simple pipe format: "songName|artistName" — much harder for LLM to mess up than JSON.
     */
    private String extractSongQuery(String message, boolean isCloud) {
        List<Map<String, Object>> messages = new ArrayList<>();

        Map<String, Object> sysMsg = new LinkedHashMap<>();
        sysMsg.put("role", "system");
        sysMsg.put("content",
            "你是一个音乐搜索助手。用户说了一句话，请从中提取或推荐一首歌。\n\n" +
            "输出格式：只输出一行「歌曲名|歌手名」，不要任何其他文字。\n\n" +
            "规则：\n" +
            "1. 如果用户指定了歌曲：提取歌名和歌手（如果没提歌手，请你自行补全最知名的演唱者）\n" +
            "   例：用户说「我想听周杰伦的双截棍」 → 输出：双截棍|周杰伦\n" +
            "   例：用户说「放晴天」 → 输出：晴天|周杰伦\n" +
            "   例：用户说「来首浮夸」 → 输出：浮夸|陈奕迅\n" +
            "2. 如果用户表达了心情/状态但没有指定歌曲：推荐一首真实存在的、匹配该心情的华语歌\n" +
            "   例：用户说「今天心情不好」 → 输出：孤勇者|陈奕迅\n" +
            "   例：用户说「好开心」 → 输出：阳光宅男|周杰伦\n" +
            "3. 如果用户只是纯聊天（问候、问功能等）：输出：-\n" +
            "   例：用户说「你好」 → 输出：-\n" +
            "4. 如果用户输入的是拼音，请转换为中文歌名和歌手\n" +
            "   例：用户说「Zhou Jie Lun Ke Ai Nv Ren」 → 输出：可爱女人|周杰伦\n\n" +
            "重要：只输出「歌曲名|歌手名」或者「-」，一行，不要解释，不要JSON，不要markdown。");

        messages.add(sysMsg);

        Map<String, Object> userMsg = new LinkedHashMap<>();
        userMsg.put("role", "user");
        userMsg.put("content", message);
        messages.add(userMsg);

        Map<String, Object> requestBody = new LinkedHashMap<>();
        requestBody.put("model", deepseekModel);
        requestBody.put("messages", messages);
        requestBody.put("stream", false);
        requestBody.put("temperature", 0.1);
        requestBody.put("max_tokens", 50);

        try {
            String jsonBody = objectMapper.writeValueAsString(requestBody);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(deepseekApiUrl))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + deepseekApiKey)
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonNode root = objectMapper.readTree(response.body());
                String content = root.path("choices").get(0).path("message").path("content").asText();
                log.info("LLM song extraction raw: {}", content);

                // Parse "songName|artistName" or "-"
                String cleaned = content.trim();
                // Remove any markdown or quotes that LLM might add
                cleaned = cleaned.replaceAll("^[`'\"*#\\s]+|[`'\"*#\\s]+$", "");

                if ("-".equals(cleaned) || cleaned.isEmpty()) {
                    // Pure chat, no song intent → use keyword extraction as fallback
                    return fallbackQuery(message);
                }

                // Check for pipe separator
                if (cleaned.contains("|")) {
                    String[] parts = cleaned.split("\\|", 2);
                    String song = parts[0].trim();
                    String artist = parts.length > 1 ? parts[1].trim() : "";
                    if (!song.isEmpty()) {
                        return artist.isEmpty() ? song : song + " " + artist;
                    }
                }

                // No pipe found — treat the whole response as the search query
                return cleaned;
            }
        } catch (Exception e) {
            log.warn("Song extraction LLM call failed, using keyword fallback: {}", e.getMessage());
        }

        return fallbackQuery(message);
    }

    /**
     * Fallback: use keyword extraction when LLM call fails.
     */
    private String fallbackQuery(String message) {
        String kw = extractKeyword(message);
        return kw.isEmpty() ? message : kw;
    }

    // ==================== Phase 3: Streaming Chat Response ====================

    private void streamChatResponse(SseEmitter emitter, String message, String mode,
                                     List<Map<String, Object>> history,
                                     String searchQuery,
                                     List<Map<String, Object>> searchResults,
                                     int searchTotal, String searchSource) throws IOException, InterruptedException {
        List<Map<String, Object>> messages = new ArrayList<>();

        // Build context-aware system prompt
        Map<String, Object> sysMsg = new LinkedHashMap<>();
        sysMsg.put("role", "system");
        sysMsg.put("content", buildChatSystemPrompt(mode, searchQuery, searchResults, searchTotal, searchSource));
        messages.add(sysMsg);

        // Conversation history
        if (history != null) {
            int start = Math.max(0, history.size() - 20);
            for (int i = start; i < history.size(); i++) {
                Map<String, Object> h = history.get(i);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("role", h.getOrDefault("role", "user"));
                m.put("content", h.getOrDefault("content", ""));
                messages.add(m);
            }
        }

        Map<String, Object> userMsg = new LinkedHashMap<>();
        userMsg.put("role", "user");
        userMsg.put("content", message);
        messages.add(userMsg);

        Map<String, Object> requestBody = new LinkedHashMap<>();
        requestBody.put("model", deepseekModel);
        requestBody.put("messages", messages);
        requestBody.put("stream", true);
        requestBody.put("temperature", 0.7);
        requestBody.put("max_tokens", 1024);

        String jsonBody = objectMapper.writeValueAsString(requestBody);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(deepseekApiUrl))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + deepseekApiKey)
                .timeout(Duration.ofSeconds(60))
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();

        HttpResponse<java.io.InputStream> response = httpClient.send(request,
                HttpResponse.BodyHandlers.ofInputStream());

        if (response.statusCode() != 200) {
            String errorBody = new String(response.body().readAllBytes());
            log.error("DeepSeek API error: status={}, body={}", response.statusCode(), errorBody);
            sendEvent(emitter, "output", "{\"type\":\"assistant\",\"text\":\"" +
                    escapeJson("AI服务暂时不可用，请稍后重试。") + "\"}");
            return;
        }

        // Parse SSE stream from DeepSeek
        java.io.BufferedReader reader = new java.io.BufferedReader(
                new java.io.InputStreamReader(response.body()));
        String line;

        while ((line = reader.readLine()) != null) {
            if (line.startsWith("data: ")) {
                String data = line.substring(6);
                if ("[DONE]".equals(data)) break;

                try {
                    JsonNode node = objectMapper.readTree(data);
                    JsonNode choices = node.path("choices");
                    if (choices.size() > 0) {
                        JsonNode delta = choices.get(0).path("delta");
                        JsonNode cNode = delta.path("content");
                        JsonNode rcNode = delta.path("reasoning_content");
                        String content = (!cNode.isNull() && !cNode.asText().isEmpty())
                                ? cNode.asText()
                                : (rcNode.isNull() ? "" : rcNode.asText());
                        if (!content.isEmpty() && !"null".equals(content)) {
                            sendEvent(emitter, "output",
                                    "{\"type\":\"assistant\",\"text\":\"" + escapeJson(content) + "\"}");
                        }
                    }
                } catch (Exception e) {
                    // Skip malformed SSE chunks
                }
            }
        }
    }

    private String buildChatSystemPrompt(String mode, String searchQuery,
                                          List<Map<String, Object>> searchResults,
                                          int searchTotal, String searchSource) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是 Rhythm Master 音乐播放器的 AI 助手，风格温暖简洁。\n\n");

        boolean isCloud = "cloud".equals(mode);

        sb.append("用户消息已用于搜索: \"").append(searchQuery).append("\"\n");
        sb.append("当前").append(isCloud ? "云端" : "本地").append("模式。\n");

        if (searchResults != null && !searchResults.isEmpty()) {
            sb.append("已在").append(searchSource).append("找到 ").append(searchTotal)
              .append(" 个结果，Top ").append(searchResults.size()).append(" 如下：\n");
            for (int i = 0; i < searchResults.size(); i++) {
                Map<String, Object> r = searchResults.get(i);
                sb.append(i + 1).append(". ").append(r.get("title"));
                Object author = r.get("author");
                if (author != null && !author.toString().isEmpty()) {
                    sb.append(" - ").append(author);
                }
                sb.append("\n");
            }
            sb.append("\n回复要求：2-4句话简要介绍歌曲（如果认识的话），然后说「以下是为您找到的匹配结果」，系统会自动展示。\n");
        } else {
            sb.append("未在").append(searchSource).append("找到匹配结果。\n");
            sb.append("回复要求：告知用户未找到，建议换个关键词试试，回复要友好。\n");
        }

        sb.append("\n重要：不要输出任何JSON、代码块或```标记。系统会自动添加搜索结果。");
        return sb.toString();
    }

    private String buildFallbackReply(String searchQuery,
                                       List<Map<String, Object>> searchResults,
                                       int searchTotal, String searchSource) {
        if (searchResults != null && !searchResults.isEmpty()) {
            return "为您在" + searchSource + "找到了 " + searchResults.size() + " 个结果：";
        }
        return "抱歉，未能在" + searchSource + "找到「" + searchQuery + "」的相关结果。";
    }

    // ==================== Fallback (No API Key) ====================

    private void fallbackKeywordChat(SseEmitter emitter, String message, String mode) throws IOException {
        sendEvent(emitter, "status", "{\"status\": \"thinking\", \"message\": \"正在分析您的请求...\"}");

        String lowerMessage = message.toLowerCase();
        boolean isSearchIntent = lowerMessage.contains("搜索") || lowerMessage.contains("search")
                || lowerMessage.contains("查找") || lowerMessage.contains("找")
                || lowerMessage.contains("find") || lowerMessage.contains("有什么")
                || lowerMessage.contains("推荐") || lowerMessage.contains("播放")
                || lowerMessage.contains("play") || lowerMessage.contains("有哪些")
                || lowerMessage.contains("听") || lowerMessage.contains("想听");

        if (!isSearchIntent) {
            sendEvent(emitter, "status", "{\"status\": \"processing\"}");
            String response = "你好！我是 Rhythm Master AI 助手。\n"
                    + "当前为离线模式（未配置AI API）。\n"
                    + "你可以使用搜索功能查找本地音乐，例如：「搜索 周杰伦」。";
            sendEvent(emitter, "output", "{\"type\":\"assistant\",\"text\":\"" + escapeJson(response) + "\"}");
        } else {
            String keyword = extractKeyword(message);
            if (keyword.isEmpty()) keyword = message;
            boolean isCloudMode = "cloud".equals(mode);

            if (isCloudMode) {
                sendEvent(emitter, "status", "{\"status\": \"processing\", \"message\": \"正在B站搜索: " + escapeJson(keyword) + "...\"}");
                Map<String, Object> biliResult = biliService.searchVideos(keyword, 1);
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> videos = (List<Map<String, Object>>) biliResult.get("videos");
                int total = (int) biliResult.getOrDefault("total", 0);
                List<Map<String, Object>> top3 = (videos != null && !videos.isEmpty())
                        ? new ArrayList<>(videos.subList(0, Math.min(3, videos.size())))
                        : List.of();
                String jsonTracks = objectMapper.writeValueAsString(top3);
                String responseText = "在B站为您找到 " + total + " 个相关视频，以下是Top " + top3.size() + "：\n\n```tracks\n" + jsonTracks + "\n```";
                sendEvent(emitter, "output", "{\"type\":\"assistant\",\"text\":\"" + escapeJson(responseText) + "\"}");
            } else {
                sendEvent(emitter, "status", "{\"status\": \"processing\", \"message\": \"正在本地曲库搜索: " + escapeJson(keyword) + "...\"}");
                List<Track> tracks = trackService.searchTracksSimple(keyword, 3);
                String jsonTracks = objectMapper.writeValueAsString(tracks);
                String responseText = "在本地曲库为您找到 " + tracks.size() + " 首相关曲目：\n\n```tracks\n" + jsonTracks + "\n```";
                sendEvent(emitter, "output", "{\"type\":\"assistant\",\"text\":\"" + escapeJson(responseText) + "\"}");
            }
        }

        sendEvent(emitter, "done", "{}");
        emitter.complete();
    }

    // ==================== Utilities ====================

    /**
     * Search B站 and return tracks in standardized map format (top 3).
     */
    private List<Map<String, Object>> searchBili(String query) {
        try {
            Map<String, Object> biliResult = biliService.searchVideos(query, 1);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> videos = (List<Map<String, Object>>) biliResult.get("videos");
            if (videos != null && !videos.isEmpty()) {
                return new ArrayList<>(videos.subList(0, Math.min(3, videos.size())));
            }
        } catch (Exception e) {
            log.warn("B站 search failed for '{}': {}", query, e.getMessage());
        }
        return null;
    }

    private String extractKeyword(String message) {
        String kw = message
            .replaceAll("我要听|我想听|给我放|播放一首|来一首|听一首|放一首|搜索|查找|找一下|找一首|找|播放|有没有|有什么|给我|我想|推荐|帮我", " ")
            .replaceAll("[，。！？、；：《》（）【】\"'\\[\\]\\s]+", " ")
            .replaceAll("的歌|的歌曲|的音乐|的", " ")
            .trim();
        return kw;
    }

    private void sendEvent(SseEmitter emitter, String name, String data) throws IOException {
        emitter.send(SseEmitter.event()
                .name(name)
                .data(data));
    }

    private String escapeJson(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
