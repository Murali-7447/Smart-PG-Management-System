package com.pgmanagement.smartpg.dto.operations;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class NoticeResponse {
    private Long id;
    private String title;
    private String content;
    private String noticeType;
    private Long propertyId;
    private String propertyName;
    private String postedByName;
    private Boolean active;
    private LocalDateTime createdAt;
}
