package com.rhythmmaster.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BiliSaved {
    private Long id;
    private String bvid;
    private String title;
    private String author;
    private Double duration;
    private String pic;
    private LocalDateTime createdAt;
}
