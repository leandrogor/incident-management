package com.bdo.incidents.service;

import com.bdo.incidents.dto.CreateIncidentRequest;
import com.bdo.incidents.dto.IncidentResponse;
import com.bdo.incidents.dto.UpdateIncidentStatusRequest;
import com.bdo.incidents.exception.IncidentClosedException;
import com.bdo.incidents.exception.IncidentNotFoundException;
import com.bdo.incidents.exception.InvalidUserReferenceException;
import com.bdo.incidents.model.Incident;
import com.bdo.incidents.model.IncidentStatus;
import com.bdo.incidents.model.User;
import com.bdo.incidents.repository.IncidentRepository;
import com.bdo.incidents.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class IncidentService {

    private final IncidentRepository incidentRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public IncidentService(
            IncidentRepository incidentRepository,
            UserRepository userRepository,
            Clock clock
    ) {
        this.incidentRepository = incidentRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<IncidentResponse> findAll(IncidentStatus status) {
        List<Incident> incidents = (status == null)
                ? incidentRepository.findAll()
                : incidentRepository.findByStatus(status);

        return incidents.stream()
                .map(IncidentResponse::from)
                .toList();
    }

    @Transactional
    public IncidentResponse create(CreateIncidentRequest request) {
        User assignedUser = resolveAssignedUser(request.assignedUserId());

        String normalizedTitle = request.title().trim();
        String normalizedDescription = normalizeDescription(request.description());

        Incident incidentToSave = new Incident(
                null,
                normalizedTitle,
                normalizedDescription,
                request.priority(),
                IncidentStatus.ABIERTA,
                LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS),
                assignedUser
        );

        Incident saved = incidentRepository.save(incidentToSave);
        return IncidentResponse.from(saved);
    }

    @Transactional
    public IncidentResponse updateStatus(Long id, UpdateIncidentStatusRequest request) {
        Incident existing = incidentRepository.findById(id)
                .orElseThrow(() -> new IncidentNotFoundException(id));

        if (existing.status() == IncidentStatus.CERRADA) {
            throw new IncidentClosedException(id);
        }

        incidentRepository.updateStatus(id, request.status());

        Incident updated = new Incident(
                existing.id(),
                existing.title(),
                existing.description(),
                existing.priority(),
                request.status(),
                existing.createdAt(),
                existing.assignedUser()
        );
        return IncidentResponse.from(updated);
    }

    private User resolveAssignedUser(Long assignedUserId) {
        if (assignedUserId == null) {
            return null;
        }
        return userRepository.findById(assignedUserId)
                .orElseThrow(() -> new InvalidUserReferenceException(assignedUserId));
    }

    private String normalizeDescription(String description) {
        if (description == null) {
            return null;
        }
        String trimmed = description.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
