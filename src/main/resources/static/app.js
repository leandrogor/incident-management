(() => {
    "use strict";

    const API_INCIDENTS = "/api/incidencias";
    const API_USERS = "/api/usuarios";

    const PRIORITY_LABELS = {
        ALTA: "Alta",
        MEDIA: "Media",
        BAJA: "Baja"
    };

    const STATUS_OPTIONS = [
        { value: "ABIERTA", label: "Abierta" },
        { value: "EN_CURSO", label: "En curso" },
        { value: "CERRADA", label: "Cerrada" }
    ];

    const elements = {
        statusFilter: document.getElementById("status-filter"),
        refreshBtn: document.getElementById("refresh-btn"),
        incidentCount: document.getElementById("incident-count"),
        tbody: document.getElementById("incidents-tbody"),
        errorBanner: document.getElementById("error-banner"),
        errorBannerText: document.getElementById("error-banner-text"),
        closeErrorBtn: document.getElementById("close-error-btn"),
        successBanner: document.getElementById("success-banner"),
        successBannerText: document.getElementById("success-banner-text"),
        toggleFormBtn: document.getElementById("toggle-form-btn"),
        createSection: document.getElementById("create-incident-section"),
        createForm: document.getElementById("create-incident-form"),
        cancelFormBtn: document.getElementById("cancel-form-btn"),
        submitBtn: document.getElementById("submit-incident-btn"),
        titleInput: document.getElementById("incident-title"),
        titleCounter: document.getElementById("title-counter"),
        titleError: document.getElementById("title-error"),
        prioritySelect: document.getElementById("incident-priority"),
        userSelect: document.getElementById("incident-user"),
        descriptionInput: document.getElementById("incident-description")
    };

    let successTimerId = null;

    function showError(message) {
        elements.errorBannerText.textContent = message;
        elements.errorBanner.classList.remove("hidden");
    }

    function hideError() {
        elements.errorBanner.classList.add("hidden");
        elements.errorBannerText.textContent = "";
    }

    function showSuccess(message) {
        if (successTimerId) {
            clearTimeout(successTimerId);
        }
        elements.successBannerText.textContent = message;
        elements.successBanner.classList.remove("hidden");
        successTimerId = setTimeout(() => {
            elements.successBanner.classList.add("hidden");
        }, 4000);
    }

    async function extractErrorMessage(response, fallbackMessage) {
        try {
            const data = await response.json();
            if (Array.isArray(data.fieldErrors) && data.fieldErrors.length > 0) {
                const details = data.fieldErrors
                    .map((item) => `${item.field}: ${item.message}`)
                    .join(" | ");
                return `${fallbackMessage} (${details})`;
            }
            if (data.message) {
                return `${fallbackMessage}: ${data.message}`;
            }
        } catch {
            // Response body is not JSON
        }
        return `${fallbackMessage} (HTTP ${response.status})`;
    }

    function formatDateTime(isoString) {
        if (!isoString) {
            return "-";
        }
        const date = new Date(isoString);
        if (Number.isNaN(date.getTime())) {
            return isoString;
        }
        return new Intl.DateTimeFormat("es-ES", {
            dateStyle: "short",
            timeStyle: "short"
        }).format(date);
    }

    function renderTableState(message) {
        elements.tbody.textContent = "";
        const row = document.createElement("tr");
        const cell = document.createElement("td");
        cell.colSpan = 6;
        cell.className = "table-state";
        cell.textContent = message;
        row.appendChild(cell);
        elements.tbody.appendChild(row);
    }

    function createStatusSelect(incident) {
        const select = document.createElement("select");
        select.className = `status-select status-${incident.status}`;
        select.setAttribute("aria-label", `Estado de la incidencia ${incident.id}`);

        STATUS_OPTIONS.forEach((opt) => {
            const option = document.createElement("option");
            option.value = opt.value;
            option.textContent = opt.label;
            if (opt.value === incident.status) {
                option.selected = true;
            }
            select.appendChild(option);
        });

        if (incident.status === "CERRADA") {
            select.disabled = true;
            select.title = "Una incidencia cerrada no puede reabrirse";
        } else {
            select.addEventListener("change", (event) => {
                void handleStatusChange(incident.id, incident.status, event.target.value, select);
            });
        }

        return select;
    }

    function renderIncidents(incidents) {
        const label = incidents.length === 1 ? "1 incidencia" : `${incidents.length} incidencias`;
        elements.incidentCount.textContent = label;

        if (incidents.length === 0) {
            renderTableState("No hay incidencias para el filtro seleccionado.");
            return;
        }

        elements.tbody.textContent = "";
        const fragment = document.createDocumentFragment();

        incidents.forEach((incident) => {
            const row = document.createElement("tr");

            const idCell = document.createElement("td");
            idCell.className = "col-id";
            idCell.textContent = `#${incident.id}`;
            row.appendChild(idCell);

            const titleCell = document.createElement("td");
            const titleEl = document.createElement("div");
            titleEl.className = "incident-title";
            titleEl.textContent = incident.title;
            titleCell.appendChild(titleEl);

            if (incident.description) {
                const descEl = document.createElement("div");
                descEl.className = "incident-description";
                descEl.textContent = incident.description;
                titleCell.appendChild(descEl);
            }
            row.appendChild(titleCell);

            const priorityCell = document.createElement("td");
            const priorityBadge = document.createElement("span");
            priorityBadge.className = `badge priority-${incident.priority}`;
            priorityBadge.textContent = PRIORITY_LABELS[incident.priority] || incident.priority;
            priorityCell.appendChild(priorityBadge);
            row.appendChild(priorityCell);

            const statusCell = document.createElement("td");
            statusCell.appendChild(createStatusSelect(incident));
            row.appendChild(statusCell);

            const userCell = document.createElement("td");
            if (incident.assignedUser) {
                userCell.textContent = incident.assignedUser.name;
                userCell.title = incident.assignedUser.email;
            } else {
                userCell.className = "unassigned";
                userCell.textContent = "Sin asignar";
            }
            row.appendChild(userCell);

            const dateCell = document.createElement("td");
            dateCell.className = "col-date";
            dateCell.textContent = formatDateTime(incident.createdAt);
            row.appendChild(dateCell);

            fragment.appendChild(row);
        });

        elements.tbody.appendChild(fragment);
    }

    async function loadIncidents() {
        hideError();
        const selectedStatus = elements.statusFilter.value;
        const url = selectedStatus
            ? `${API_INCIDENTS}?estado=${encodeURIComponent(selectedStatus)}`
            : API_INCIDENTS;

        try {
            const response = await fetch(url, {
                headers: { Accept: "application/json" }
            });
            if (!response.ok) {
                const message = await extractErrorMessage(
                    response,
                    "No se pudieron cargar las incidencias"
                );
                showError(message);
                renderTableState("Error al obtener los datos de la API.");
                return;
            }
            const incidents = await response.json();
            renderIncidents(incidents);
        } catch {
            showError("No se pudo conectar con el servidor. Verifica que la aplicación esté en marcha.");
            renderTableState("Error de conexión con la API.");
        }
    }

    async function loadUsers() {
        try {
            const response = await fetch(API_USERS, {
                headers: { Accept: "application/json" }
            });
            if (!response.ok) {
                return;
            }
            const users = await response.json();
            users.forEach((user) => {
                const option = document.createElement("option");
                option.value = String(user.id);
                option.textContent = `${user.name} (${user.email})`;
                elements.userSelect.appendChild(option);
            });
        } catch {
            // Non-blocking: incident creation works without user assignment
        }
    }

    async function handleStatusChange(incidentId, previousStatus, newStatus, selectElement) {
        hideError();
        selectElement.disabled = true;

        try {
            const response = await fetch(`${API_INCIDENTS}/${incidentId}/estado`, {
                method: "PATCH",
                headers: {
                    "Content-Type": "application/json",
                    Accept: "application/json"
                },
                body: JSON.stringify({ status: newStatus })
            });

            if (!response.ok) {
                selectElement.value = previousStatus;
                selectElement.disabled = previousStatus === "CERRADA";
                const message = await extractErrorMessage(
                    response,
                    `No se pudo actualizar la incidencia #${incidentId}`
                );
                showError(message);
                return;
            }

            showSuccess(`Estado de la incidencia #${incidentId} actualizado correctamente.`);
            await loadIncidents();
        } catch {
            selectElement.value = previousStatus;
            selectElement.disabled = previousStatus === "CERRADA";
            showError("Error de red al intentar actualizar el estado de la incidencia.");
        }
    }

    function setFormVisible(visible) {
        elements.createSection.classList.toggle("hidden", !visible);
        elements.toggleFormBtn.setAttribute("aria-expanded", String(visible));
        if (visible) {
            elements.titleInput.focus();
        }
    }

    function resetForm() {
        elements.createForm.reset();
        elements.titleError.textContent = "";
        elements.titleCounter.textContent = "0 / 100";
    }

    async function handleCreateSubmit(event) {
        event.preventDefault();
        hideError();
        elements.titleError.textContent = "";

        const title = elements.titleInput.value.trim();
        if (!title) {
            elements.titleError.textContent = "El título es obligatorio.";
            elements.titleInput.focus();
            return;
        }
        if (title.length > 100) {
            elements.titleError.textContent = "El título no puede superar los 100 caracteres.";
            elements.titleInput.focus();
            return;
        }

        const payload = {
            title,
            description: elements.descriptionInput.value.trim() || null,
            priority: elements.prioritySelect.value,
            assignedUserId: elements.userSelect.value ? Number(elements.userSelect.value) : null
        };

        elements.submitBtn.disabled = true;

        try {
            const response = await fetch(API_INCIDENTS, {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                    Accept: "application/json"
                },
                body: JSON.stringify(payload)
            });

            if (!response.ok) {
                const message = await extractErrorMessage(
                    response,
                    "No se pudo crear la incidencia"
                );
                showError(message);
                return;
            }

            const created = await response.json();
            resetForm();
            setFormVisible(false);

            if (elements.statusFilter.value && elements.statusFilter.value !== "ABIERTA") {
                elements.statusFilter.value = "";
            }

            showSuccess(`Incidencia #${created.id} creada con estado ABIERTA.`);
            await loadIncidents();
        } catch {
            showError("Error de red al crear la incidencia. Inténtalo de nuevo.");
        } finally {
            elements.submitBtn.disabled = false;
        }
    }

    function bindEvents() {
        elements.statusFilter.addEventListener("change", loadIncidents);
        elements.refreshBtn.addEventListener("click", loadIncidents);
        elements.closeErrorBtn.addEventListener("click", hideError);

        elements.toggleFormBtn.addEventListener("click", () => {
            const isHidden = elements.createSection.classList.contains("hidden");
            setFormVisible(isHidden);
        });

        elements.cancelFormBtn.addEventListener("click", () => {
            resetForm();
            setFormVisible(false);
        });

        elements.titleInput.addEventListener("input", () => {
            elements.titleCounter.textContent = `${elements.titleInput.value.length} / 100`;
            if (elements.titleInput.value.trim()) {
                elements.titleError.textContent = "";
            }
        });

        elements.createForm.addEventListener("submit", handleCreateSubmit);
    }

    document.addEventListener("DOMContentLoaded", () => {
        bindEvents();
        void loadUsers();
        void loadIncidents();
    });
})();
