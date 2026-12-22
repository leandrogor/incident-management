package com.bdo.incidents.dto;

import com.bdo.incidents.model.Incident;
import com.bdo.incidents.model.IncidentPriority;
import com.bdo.incidents.model.IncidentStatus;

import java.time.LocalDateTime;

public record IncidentResponse(
        Long id,
        String title,
        String description,
        IncidentPriority priority,
        IncidentStatus status,
        LocalDateTime createdAt,
        UserResponse assignedUser
) {
    public static IncidentResponse from(Incident incident) {
        return new IncidentResponse(
                incident.id(),
                incident.title(),
                incident.description(),
                incident.priority(),
                incident.status(),
                incident.createdAt(),
                UserResponse.from(incident.assignedUser())
        );
    }
}
