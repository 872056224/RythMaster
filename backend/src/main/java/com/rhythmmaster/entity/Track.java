package com.rhythmmaster.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Track {
    private Long id;
    private String trackId;
    private String title;
    private String author;
    private String dateStr;
    private String filename;
    private String subDir;
    private Long size;
    private String bvid;
    private String url;
    private Double duration;
    private LocalDateTime createdAt;
}
