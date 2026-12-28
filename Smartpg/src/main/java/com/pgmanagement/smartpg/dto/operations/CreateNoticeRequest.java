package com.pgmanagement.smartpg.dto.operations;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateNoticeRequest {

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Content is required")
    private String content;

    @NotBlank(message = "Notice type is required")
    private String noticeType;

    private Long propertyId;
}
