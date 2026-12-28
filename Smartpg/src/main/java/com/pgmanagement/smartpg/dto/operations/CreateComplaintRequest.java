package com.pgmanagement.smartpg.dto.operations;

import com.pgmanagement.smartpg.entity.ComplaintCategory;
import com.pgmanagement.smartpg.entity.ComplaintPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateComplaintRequest {

    @NotNull(message = "Category is required")
    private ComplaintCategory category;

    private ComplaintPriority priority = ComplaintPriority.MEDIUM;

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Description is required")
    private String description;
}
