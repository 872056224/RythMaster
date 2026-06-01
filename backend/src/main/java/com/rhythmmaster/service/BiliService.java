package com.rhythmmaster.service;

import java.util.List;
import java.util.Map;

public interface BiliService {
    Map<String, Object> searchVideos(String keyword, int page);
    Map<String, Object> getVideoInfo(String bvid);
    List<Map<String, String>> getDanmaku(String bvid);
    String getAudioStreamUrl(String bvid);
}
