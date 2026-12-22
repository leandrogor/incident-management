package com.bdo.incidents.service;

import com.bdo.incidents.dto.CreateIncidentRequest;
import com.bdo.incidents.dto.IncidentResponse;
import com.bdo.incidents.dto.UpdateIncidentStatusRequest;
import com.bdo.incidents.exception.IncidentClosedException;
import com.bdo.incidents.exception.IncidentNotFoundException;
import com.bdo.incidents.exception.InvalidUserReferenceException;
import com.bdo.incidents.model.Incident;
import com.bdo.incidents.model.IncidentPriority;
import com.bdo.incidents.model.IncidentStatus;
import com.bdo.incidents.model.User;
import com.bdo.incidents.repository.IncidentRepository;
import com.bdo.incidents.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IncidentServiceTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-21T12:00:00Z"),
            ZoneOffset.UTC
    );

    @Mock
    private IncidentRepository incidentRepository;

    @Mock
    private UserRepository userRepository;

    private IncidentService incidentService;

    @BeforeEach
    void setUp() {
        incidentService = new IncidentService(incidentRepository, userRepository, FIXED_CLOCK);
    }

    @Test
    void createShouldForceInitialStatusToAbiertaAndPersistIncident() {
        User user = new User(1L, "Ana García", "ana.garcia@soporte.local");
        CreateIncidentRequest request = new CreateIncidentRequest(
                "  VPN connection drops  ",
                "  Drops every 10 minutes  ",
                IncidentPriority.ALTA,
                1L
        );

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(incidentRepository.save(any(Incident.class))).thenAnswer(invocation -> {
            Incident arg = invocation.getArgument(0);
            return new Incident(
                    42L,
                    arg.title(),
                    arg.description(),
                    arg.priority(),
                    arg.status(),
                    arg.createdAt(),
                    arg.assignedUser()
            );
        });

        IncidentResponse response = incidentService.create(request);

        ArgumentCaptor<Incident> captor = ArgumentCaptor.forClass(Incident.class);
        verify(incidentRepository).save(captor.capture());

        Incident persisted = captor.getValue();
        assertThat(persisted.status()).isEqualTo(IncidentStatus.ABIERTA);
        assertThat(persisted.title()).isEqualTo("VPN connection drops");
        assertThat(persisted.description()).isEqualTo("Drops every 10 minutes");
        assertThat(persisted.createdAt()).isEqualTo(LocalDateTime.of(2026, 12, 21, 12, 0));

        assertThat(response.id()).isEqualTo(42L);
        assertThat(response.status()).isEqualTo(IncidentStatus.ABIERTA);
        assertThat(response.assignedUser().id()).isEqualTo(1L);
    }

    @Test
    void createShouldFailWhenAssignedUserDoesNotExist() {
        CreateIncidentRequest request = new CreateIncidentRequest(
                "Broken printer",
                null,
                IncidentPriority.BAJA,
                999L
        );

        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> incidentService.create(request))
                .isInstanceOf(InvalidUserReferenceException.class)
                .hasMessageContaining("999");

        verify(incidentRepository, never()).save(any());
    }

    @Test
    void findAllShouldQueryByStatusWhenFilterIsProvided() {
        Incident openIncident = new Incident(
                1L,
                "Disk full",
                "Root partition at 99%",
                IncidentPriority.ALTA,
                IncidentStatus.ABIERTA,
                LocalDateTime.of(2026, 12, 20, 9, 0),
                null
        );
        when(incidentRepository.findByStatus(IncidentStatus.ABIERTA)).thenReturn(List.of(openIncident));

        List<IncidentResponse> result = incidentService.findAll(IncidentStatus.ABIERTA);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).status()).isEqualTo(IncidentStatus.ABIERTA);
        verify(incidentRepository).findByStatus(IncidentStatus.ABIERTA);
        verify(incidentRepository, never()).findAll();
    }

    @Test
    void updateStatusShouldUpdateOpenIncidentSuccessfully() {
        Incident existing = new Incident(
                10L,
                "Timeout on login",
                "Auth service responds slowly",
                IncidentPriority.MEDIA,
                IncidentStatus.ABIERTA,
                LocalDateTime.of(2026, 12, 21, 10, 0),
                null
        );
        when(incidentRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(incidentRepository.updateStatus(10L, IncidentStatus.EN_CURSO)).thenReturn(1);

        IncidentResponse response = incidentService.updateStatus(
                10L,
                new UpdateIncidentStatusRequest(IncidentStatus.EN_CURSO)
        );

        assertThat(response.status()).isEqualTo(IncidentStatus.EN_CURSO);
        verify(incidentRepository).updateStatus(10L, IncidentStatus.EN_CURSO);
    }

    @Test
    void updateStatusShouldRejectReopeningClosedIncident() {
        Incident closedIncident = new Incident(
                5L,
                "Resolved typo",
                "Already fixed",
                IncidentPriority.BAJA,
                IncidentStatus.CERRADA,
                LocalDateTime.of(2026, 12, 19, 16, 0),
                null
        );
        when(incidentRepository.findById(5L)).thenReturn(Optional.of(closedIncident));
        UpdateIncidentStatusRequest reopenRequest = new UpdateIncidentStatusRequest(IncidentStatus.ABIERTA);

        assertThatThrownBy(() -> incidentService.updateStatus(5L, reopenRequest))
                .isInstanceOf(IncidentClosedException.class)
                .hasMessageContaining("CERRADA");

        verify(incidentRepository, never()).updateStatus(any(), any());
    }

    @Test
    void updateStatusShouldThrowNotFoundWhenIncidentDoesNotExist() {
        when(incidentRepository.findById(404L)).thenReturn(Optional.empty());
        UpdateIncidentStatusRequest updateRequest = new UpdateIncidentStatusRequest(IncidentStatus.EN_CURSO);

        assertThatThrownBy(() -> incidentService.updateStatus(404L, updateRequest))
                .isInstanceOf(IncidentNotFoundException.class)
                .hasMessageContaining("404");

        verify(incidentRepository, never()).updateStatus(any(), any());
    }
}
