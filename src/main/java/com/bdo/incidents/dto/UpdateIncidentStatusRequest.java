package com.bdo.incidents.dto;

import com.bdo.incidents.model.IncidentStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateIncidentStatusRequest(
        @NotNull(message = "Status is required")
        IncidentStatus status
) {
}
