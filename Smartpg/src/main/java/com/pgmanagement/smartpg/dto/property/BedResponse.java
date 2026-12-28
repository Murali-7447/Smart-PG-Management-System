package com.pgmanagement.smartpg.dto.property;

import com.pgmanagement.smartpg.entity.BedStatus;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class BedResponse {
    private Long id;
    private String bedCode;
    private BedStatus status;
}
