package com.bdo.incidents.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class IncidentApiIntegrationTest {

    private static final String INCIDENTS_API = "/api/incidencias";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void listIncidentsShouldReturnSeededData() throws Exception {
        mockMvc.perform(get(INCIDENTS_API))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].id").isNumber())
                .andExpect(jsonPath("$[0].title").isNotEmpty());
    }

    @Test
    void listIncidentsShouldFilterByStatus() throws Exception {
        mockMvc.perform(get(INCIDENTS_API).param("estado", "ABIERTA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].status").value("ABIERTA"))
                .andExpect(jsonPath("$[1].status").value("ABIERTA"));
    }

    @Test
    void listIncidentsWithInvalidStatusShouldReturnUnified400Error() throws Exception {
        MvcResult result = mockMvc.perform(get(INCIDENTS_API).param("estado", "INVALIDA"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.path").value(INCIDENTS_API))
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .contains("ABIERTA, EN_CURSO, CERRADA");
    }

    @Test
    void createIncidentShouldReturn201WithInitialStatusAbierta() throws Exception {
        String payload = """
                {
                  "title": "Fallo en impresora planta 2",
                  "description": "No responde desde la red corporativa",
                  "priority": "MEDIA",
                  "assignedUserId": 1
                }
                """;

        MvcResult result = mockMvc.perform(post(INCIDENTS_API)
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.status").value("ABIERTA"))
                .andExpect(jsonPath("$.priority").value("MEDIA"))
                .andExpect(jsonPath("$.assignedUser.id").value(1))
                .andExpect(jsonPath("$.assignedUser.name").value("Ana García"))
                .andReturn();

        assertThat(result.getResponse().getHeader("Location"))
                .contains("/api/incidencias/");
    }

    @Test
    void createIncidentWithInvalidPayloadShouldReturn400WithFieldErrors() throws Exception {
        String payload = """
                {
                  "title": "   ",
                  "priority": null
                }
                """;

        mockMvc.perform(post(INCIDENTS_API)
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value(INCIDENTS_API))
                .andExpect(jsonPath("$.fieldErrors.length()").value(2));
    }

    @Test
    void patchStatusShouldTransitionOpenIncidentToEnCurso() throws Exception {
        mockMvc.perform(patch(INCIDENTS_API + "/1/estado")
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content("{\"status\": \"EN_CURSO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("EN_CURSO"));
    }

    @Test
    void patchStatusOnClosedIncidentShouldReturn409Conflict() throws Exception {
        MvcResult result = mockMvc.perform(patch(INCIDENTS_API + "/5/estado")
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content("{\"status\": \"ABIERTA\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.path").value(INCIDENTS_API + "/5/estado"))
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .contains("CERRADA");
    }

    @Test
    void patchStatusOnMissingIncidentShouldReturn404NotFound() throws Exception {
        mockMvc.perform(patch(INCIDENTS_API + "/9999/estado")
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content("{\"status\": \"CERRADA\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.path").value(INCIDENTS_API + "/9999/estado"));
    }
}
