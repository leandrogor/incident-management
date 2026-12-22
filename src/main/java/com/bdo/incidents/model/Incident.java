package com.bdo.incidents.model;

import java.time.LocalDateTime;

public record Incident(
        Long id,
        String title,
        String description,
        IncidentPriority priority,
        IncidentStatus status,
        LocalDateTime createdAt,
        User assignedUser
) {
}
