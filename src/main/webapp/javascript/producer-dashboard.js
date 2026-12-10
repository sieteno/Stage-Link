// =========================================================================
// StageLink · Gestión de talento
// -------------------------------------------------------------------------
// Requiere (en este orden): app.js -> producer-data.js -> producer-dashboard.js
// Caso de uso: CU-10 (Gestionar postulaciones) y lista "Mis convocatorias".
// Si la cuenta es de Artista, este script no modifica la página.
// =========================================================================
(() => {
  "use strict";

  const App = window.StageLinkApp;
  const Data = window.StageLinkProducer;

  const $ = (selector, root = document) => root.querySelector(selector);

  const producerView = $("#producer-dashboard");
  const actorView = $("#actor-dashboard");

  if (!App || !Data || !producerView) {
    console.error("producer-dashboard.js: faltan app.js, producer-data.js o el HTML de dashboard.jsp.");
    return;
  }

  // Un Artista conserva su vista tal como está
  if (App.getRole() !== "producer") return;

  const esc = App.escapeHtml;

  const notice = $("#producer-sub-notice");
  const auditionList = $("#management-list");
  const auditionSelect = $("#managed-audition");
  const statsBox = $("#candidate-stats");
  const filtersBox = $("#cand-filters");
  const candidateList = $("#candidate-list");

  const dialog = $("#candidate-dialog");
  const dialogSub = $("#candidate-dialog-sub");
  const dialogBody = $("#candidate-dialog-body");
  const dialogSave = $("#candidate-save-note");

  const FILTERS = [
    ["all", "Todas"],
    ["pending", "Pendiente"],
    ["shortlisted", "En preselección"],
    ["accepted", "Aceptada"],
    ["rejected", "Rechazada"]
  ];

  const MATERIAL_ICONS = {
    image: '<rect x="3" y="4" width="18" height="16" rx="2"></rect><circle cx="9" cy="10" r="2"></circle><path d="m21 16-5-5-8 9"></path>',
    video: '<rect x="3" y="5" width="18" height="14" rx="2"></rect><path d="m10 9 5 3-5 3V9Z"></path>',
    document: '<path d="M6 3h9l4 4v14H6V3Z"></path><path d="M14 3v5h5M9 13h6M9 17h6"></path>'
  };

  // Estado de la pantalla
  let selectedId = null;
  let statusFilter = "all";
  let dialogCandidateId = null;
  let dialogRating = 0;
  let refreshing = false;
  let mutations = 0;
  let revision = 0;
  let serverSnapshot = "";

  async function refreshCandidates(manual = false) {
    if (!$("#producer-server-data") || refreshing || mutations || dialog.open || document.hidden) return;
    const active = document.activeElement;
    if (!manual && active?.matches("#managed-audition, [data-status-for]")) return;
    const button = $("#refresh-candidates");
    const message = $("#producer-refresh-message");
    const startedAt = revision;
    refreshing = true;
    button.disabled = true;
    try {
      const response = await fetch("producer-state.jsp", {
        credentials: "same-origin", cache: "no-store", headers: { Accept: "application/json" }
      });
      const state = await response.json();
      if (!response.ok || state.error) throw new Error(state.message || "No se pudieron actualizar las postulaciones.");
      if (revision !== startedAt || mutations || dialog.open) return;
      const snapshot = JSON.stringify(state);
      if (snapshot !== serverSnapshot) {
        Data.replaceServerState(state);
        renderSubscriptionNotice();
        serverSnapshot = snapshot;
        if (!Data.getAudition(selectedId)) selectedId = pickInitialAudition();
        renderAll();
      }
      message.textContent = manual ? "Postulaciones actualizadas." : "";
      message.hidden = !manual;
    } catch (error) {
      message.textContent = "No se pudieron actualizar las postulaciones. Pulsa Actualizar postulaciones para intentarlo de nuevo.";
      message.hidden = false;
    } finally {
      refreshing = false;
      button.disabled = false;
    }
  }

  // ---------------------------------------------------------------------
  // Utilidades
  // ---------------------------------------------------------------------
  function initials(name) {
    return String(name || "SL")
      .trim()
      .split(/\s+/)
      .slice(0, 2)
      .map((word) => word[0] || "")
      .join("")
      .toUpperCase();
  }

  function starsText(rating) {
    const value = Math.max(0, Math.min(5, Number(rating) || 0));
    return "★".repeat(value) + "☆".repeat(5 - value);
  }

  function candidateAvatar(candidate) {
    return candidate.avatarUrl && /^avatar\?user=[0-9]+$/.test(candidate.avatarUrl)
      ? '<img src="' + esc(candidate.avatarUrl) + '" alt="">'
      : esc(initials(candidate.name));
  }

  function roleNameOf(audition, roleId, previousName) {
    const role = audition && audition.roles.find((item) => item.id === roleId);
    return role ? role.name : previousName || "Rol sin especificar";
  }

  function emptyState(title, text) {
    return `
      <div class="empty-state card">
        <div class="empty-state-inner">
          <h3>${esc(title)}</h3>
          <p>${esc(text)}</p>
        </div>
      </div>`;
  }

  // ---------------------------------------------------------------------
  // Aviso de suscripción
  // ---------------------------------------------------------------------
  function renderSubscriptionNotice() {
    if (Data.hasActiveSubscription()) {
      notice.hidden = true;
      return;
    }
    notice.dataset.type = "info";
    notice.removeAttribute("role");
    notice.innerHTML =
      'Aún no tienes una suscripción activa. Puedes gestionar postulaciones, pero necesitas ' +
      'suscribirte para publicar convocatorias. <a href="subscription.jsp"><strong>Ver planes</strong></a>';
    notice.hidden = false;
  }

  function showSubscriptionRequired() {
    notice.dataset.type = "error";
    notice.setAttribute("role", "alert");
    notice.innerHTML =
      'Necesitas una suscripción activa para publicar o reabrir convocatorias. ' +
      '<a href="subscription.jsp"><strong>Ver planes y suscribirme</strong></a>';
    notice.hidden = false;
    notice.scrollIntoView({ behavior: "smooth", block: "center" });
  }

  // ---------------------------------------------------------------------
  // Mis convocatorias
  // ---------------------------------------------------------------------
  function statusAction(audition) {
    if (audition.status === "draft") return { next: "published", label: "Publicar" };
    if (audition.status === "published") return { next: "closed", label: "Cerrar" };
    return { next: "published", label: "Reabrir" };
  }

  function renderAuditions() {
    const auditions = Data.getAuditions();

    if (auditions.length === 0) {
      auditionList.innerHTML = emptyState(
        "Aún no tienes convocatorias",
        "Cuando publiques una, aparecerá aquí con sus postulaciones."
      ) + '<a class="button" href="create-audition.jsp" style="margin-top:12px">Crear convocatoria</a>';
      return;
    }

    auditionList.innerHTML = auditions.map((audition) => {
      const total = Data.getCandidateStats(audition.id).total;
      const action = statusAction(audition);
      const selected = audition.id === selectedId;
      return `
        <article class="card management-card${selected ? " is-selected" : ""}" data-audition-id="${esc(audition.id)}">
          <div>
            <h3>${esc(audition.title)}</h3>
            <p>${esc(audition.type)} · Audición: ${esc(Data.formatDate(audition.date))}</p>
            <div class="management-meta">
              <span class="badge aud-status-${esc(audition.status)}">${esc(Data.AUDITION_STATUS[audition.status] || audition.status)}</span>
              <span class="badge">${total} ${total === 1 ? "postulación" : "postulaciones"}</span>
              <span class="badge">${audition.roles.length} ${audition.roles.length === 1 ? "rol" : "roles"}</span>
            </div>
            <div class="management-card-actions" style="margin-top: 12px">
              <button class="button small" type="button" data-select-audition="${esc(audition.id)}" aria-controls="candidate-results" aria-pressed="${selected}">Ver candidatos</button>
              <a class="button secondary small" href="edit-audition.jsp?id=${encodeURIComponent(audition.id)}">Editar</a>
              <button class="button secondary small" type="button" data-audition-status="${esc(audition.id)}" data-next-status="${esc(action.next)}">${esc(action.label)}</button>
            </div>
          </div>
        </article>`;
    }).join("");
  }

  function renderAuditionSelect() {
    const auditions = Data.getAuditions();
    auditionSelect.innerHTML = auditions.map((audition) => {
      const total = Data.getCandidateStats(audition.id).total;
      return `<option value="${esc(audition.id)}"${audition.id === selectedId ? " selected" : ""}>${esc(audition.title)} (${total})</option>`;
    }).join("");
    auditionSelect.disabled = auditions.length === 0;
  }

  // ---------------------------------------------------------------------
  // Estadísticas, filtros y candidatos
  // ---------------------------------------------------------------------
  function renderStats() {
    const stats = Data.getCandidateStats(selectedId);
    const items = [
      ["Postulaciones", stats.total],
      ["Pendientes", stats.pending],
      ["En preselección", stats.shortlisted],
      ["Aceptadas", stats.accepted],
      ["Rechazadas", stats.rejected]
    ];
    statsBox.innerHTML = items.map(([label, value]) => `
      <div class="card stat-card"><strong>${value}</strong><span>${esc(label)}</span></div>`).join("");
  }

  function renderFilters() {
    const stats = Data.getCandidateStats(selectedId);
    filtersBox.innerHTML = FILTERS.map(([key, label]) => {
      const count = key === "all" ? stats.total : stats[key];
      return `<button class="cand-filter" type="button" data-filter="${key}" aria-pressed="${statusFilter === key}">${esc(label)} (${count})</button>`;
    }).join("");
  }

  function renderCandidates() {
    if (!selectedId) {
      candidateList.innerHTML = emptyState("Sin convocatoria seleccionada", "Crea o selecciona una convocatoria para ver sus candidatos.");
      return;
    }

    const audition = Data.getAudition(selectedId);
    let candidates = Data.getCandidates(selectedId);

    if (candidates.length === 0) {
      candidateList.innerHTML = emptyState("Aún no hay postulaciones", "Cuando los artistas se postulen a esta convocatoria, aparecerán aquí.");
      return;
    }

    if (statusFilter !== "all") {
      candidates = candidates.filter((candidate) => candidate.status === statusFilter);
    }

    if (candidates.length === 0) {
      candidateList.innerHTML = emptyState("Sin resultados", "Ninguna postulación tiene este estado. Prueba con otro filtro.");
      return;
    }

    candidateList.innerHTML = candidates.map((candidate) => {
      const options = Object.entries(Data.APPLICATION_STATUS).map(([value, label]) =>
        `<option value="${esc(value)}"${value === candidate.status ? " selected" : ""}>${esc(label)}</option>`
      ).join("");

      const ratingLabel = candidate.rating
        ? `Calificación: ${candidate.rating} de 5`
        : "Sin calificar";

      return `
        <article class="card candidate-card" data-candidate-id="${esc(candidate.id)}">
          <span class="avatar" aria-hidden="true">${candidateAvatar(candidate)}</span>
          <div>
            <h3>${esc(candidate.name)}</h3>
            <p>${[candidate.city, candidate.age ? candidate.age + " años" : "", roleNameOf(audition, candidate.roleId, candidate.roleName)].filter(Boolean).map(esc).join(" · ")}</p>
            <div class="cand-tags">
              <span class="badge cand-status-${esc(candidate.status)}">${esc(Data.APPLICATION_STATUS[candidate.status] || candidate.status)}</span>
              <span class="badge">Postulado: ${esc(Data.formatDate(candidate.appliedAt))}</span>
              <span class="badge" aria-label="${esc(ratingLabel)}">${candidate.rating ? esc(starsText(candidate.rating)) : "Sin calificar"}</span>
            </div>
            ${candidate.note ? `<p style="margin-top: 8px"><strong>Nota privada:</strong> ${esc(candidate.note)}</p>` : ""}
          </div>
          <div class="candidate-actions">
            <label class="sr-only" for="status-${esc(candidate.id)}">Estado de la postulación de ${esc(candidate.name)}</label>
            <select class="select status-select" id="status-${esc(candidate.id)}" data-status-for="${esc(candidate.id)}">${options}</select>
            <button class="button secondary small" type="button" data-view-candidate="${esc(candidate.id)}">Ver perfil</button>
          </div>
        </article>`;
    }).join("");
  }

  // Redibuja lo que depende de los candidatos y la convocatoria seleccionada
  function renderAll() {
    const selected = Data.getAudition(selectedId);
    $("#candidate-panel-title").textContent = selected ? "Postulaciones: " + selected.title : "Postulaciones recibidas";
    $("#candidate-results-title").textContent = selected ? "Candidatos de " + selected.title : "Candidatos";
    renderAuditions();
    renderAuditionSelect();
    renderStats();
    renderFilters();
    renderCandidates();
  }

  function selectAudition(id, reveal = false) {
    selectedId = id;
    statusFilter = "all";
    renderAll();
    const url = new URL(window.location.href);
    url.searchParams.set("audition", id);
    if (reveal) url.hash = "candidate-results";
    window.history.replaceState(null, "", url);
    if (reveal) {
      const panel = $("#candidate-results");
      panel.focus({ preventScroll: true });
      panel.scrollIntoView({ behavior: "smooth", block: "start" });
    }
  }

  function paintRating() {
    $$stars().forEach((button) => {
      button.classList.toggle("is-active", Number(button.dataset.star) <= dialogRating);
      button.setAttribute("aria-pressed", String(Number(button.dataset.star) <= dialogRating));
    });
  }

  function $$stars() {
    return Array.from(dialogBody.querySelectorAll("[data-star]"));
  }

  function openCandidate(id) {
    const candidate = Data.getCandidate(id);
    if (!candidate) return;
    $("#candidate-save-error").hidden = true;
    const audition = Data.getAudition(candidate.auditionId);

    dialogCandidateId = id;
    dialogRating = candidate.rating || 0;

    dialogSub.textContent = `${roleNameOf(audition, candidate.roleId, candidate.roleName)} · ${audition ? audition.title : ""}`;

    const facts = [
      ["Edad", candidate.age ? candidate.age + " años" : null],
      ["Estatura", candidate.height],
      ["Personajes que puede interpretar", candidate.gender],
      ["Rango de representación", candidate.ageRange],
      ["Idiomas", candidate.languages],
      ["Teléfono", candidate.phone],
      ["Postulación", Data.formatDate(candidate.appliedAt)],
      ["Estado", Data.APPLICATION_STATUS[candidate.status] || candidate.status]
    ].map(([label, value]) => `
      <div class="cand-fact"><small>${esc(label)}</small><strong>${esc(value || "Sin definir")}</strong></div>`).join("");

    const skills = (candidate.skills || []).map((skill) => `<span class="badge">${esc(skill)}</span>`).join("");

    const materials = (candidate.materials || []).map((material) => {
      const label = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" aria-hidden="true">${MATERIAL_ICONS[material.type] || MATERIAL_ICONS.document}</svg>${esc(material.name)}`;
      if (material.url && (/^https?:\/\//i.test(material.url) || /^material\?id=[0-9]+$/.test(material.url))) {
        return `<a class="material-chip" href="${esc(material.url)}" target="_blank" rel="noopener noreferrer">${label}</a>`;
      }
      return `<span class="material-chip">${label}</span>`;
    }).join("");

    const stars = [1, 2, 3, 4, 5].map((n) =>
      `<button class="star-button" type="button" data-star="${n}" aria-label="${n} ${n === 1 ? "estrella" : "estrellas"}" aria-pressed="false">★</button>`
    ).join("");

    const history = (candidate.workHistory || []).map(item => `
      <article class="card panel">
        <h4>${esc(item.production)}</h4>
        <p>${[item.company, item.role, item.year].filter(Boolean).map(esc).join(" · ")}</p>
        <p>${esc(item.description || "")}</p>
      </article>`).join("");

    dialogBody.innerHTML = `
      <div class="cand-detail-head">
        <span class="avatar" aria-hidden="true">${candidateAvatar(candidate)}</span>
        <div>
          <h3>${esc(candidate.name)}</h3>
          <p>${esc(candidate.city)}</p>
        </div>
      </div>
      <div class="cand-facts">${facts}</div>
      <div class="detail-section">
        <h3>Habilidades</h3>
        <div class="badge-row">${skills || '<span class="form-note">Sin habilidades registradas.</span>'}</div>
      </div>
      <div class="detail-section" style="margin-top: 16px">
        <h3>Biografía</h3>
        <p>${esc(candidate.bio || "Sin biografía.")}</p>
      </div>
      ${candidate.applicantNote ? `
      <div class="detail-section" style="margin-top: 16px">
        <h3>Nota del artista</h3>
        <p>${esc(candidate.applicantNote)}</p>
      </div>` : ""}
      <div class="detail-section" style="margin-top: 16px">
        <h3>Experiencia en producciones</h3>
        ${history || '<p class="form-note">Sin experiencia registrada.</p>'}
      </div>
      <div class="detail-section" style="margin-top: 16px">
        <h3>Materiales enviados</h3>
        <div class="material-chips">${materials || '<span class="form-note">No adjuntó materiales.</span>'}</div>
      </div>
      <div class="private-note">
        <span class="field-label">Calificación</span>
        <div class="rating" role="group" aria-label="Calificación del candidato">${stars}</div>
        <label class="field" style="margin-top: 12px">
          <span class="field-label">Nota privada</span>
          <textarea class="textarea" id="dialog-note" maxlength="500" placeholder="Solo tú puedes ver esta nota.">${esc(candidate.note || "")}</textarea>
          <span class="field-hint">Solo la ve tu compañía. Máximo 500 caracteres.</span>
        </label>
      </div>`;

    paintRating();

    if (typeof dialog.showModal === "function") dialog.showModal();
    else dialog.setAttribute("open", "");
    document.body.classList.add("modal-open");
  }

  function closeDialog() {
    if (typeof dialog.close === "function") dialog.close();
    else dialog.removeAttribute("open");
    document.body.classList.remove("modal-open");
    dialogCandidateId = null;
  }

  async function saveDialog() {
    if (!dialogCandidateId) return;
    const candidate = Data.getCandidate(dialogCandidateId);
    if (!candidate) return;
    const noteField = $("#dialog-note");
    const note = noteField ? noteField.value : "";
    const errorMessage = $("#candidate-save-error");
    dialogSave.disabled = true;
    mutations += 1;
    revision += 1;
    try {
      await App.postApplication(candidate, { rating: dialogRating, note });
      Data.setCandidateRating(candidate.id, dialogRating);
      Data.setCandidateNote(candidate.id, note);
      errorMessage.hidden = true;
      closeDialog();
      renderCandidates();
    } catch (error) {
      errorMessage.textContent = error.message;
      errorMessage.hidden = false;
    } finally {
      mutations -= 1;
      revision += 1;
      dialogSave.disabled = false;
    }
  }

  // ---------------------------------------------------------------------
  // Eventos
  // ---------------------------------------------------------------------
  function bindEvents() {
    // Mis convocatorias: ver candidatos / cambiar estado
    auditionList.addEventListener("click", async (event) => {
      const selectButton = event.target.closest("[data-select-audition]");
      if (selectButton) {
        selectAudition(selectButton.dataset.selectAudition, true);
        return;
      }

      const statusButton = event.target.closest("[data-audition-status]");
      if (statusButton) {
        const next = statusButton.dataset.nextStatus;
        // Publicar o reabrir equivale a publicar: requiere suscripción
        if (next === "published" && !Data.hasActiveSubscription()) {
          showSubscriptionRequired();
          return;
        }
        const id = statusButton.dataset.auditionStatus;
        const message = document.querySelector("#audition-status-error");
        message.hidden = true;
        mutations += 1;
        revision += 1;
        try {
          statusButton.disabled = true;
          if (id.startsWith("db-")) {
            await App.postAudition({ id: id.slice(3), statusAction: next });
          }
          Data.setAuditionStatus(id, next);
          renderAuditions();
        } catch (error) {
          message.textContent = error.message;
          message.hidden = false;
          statusButton.disabled = false;
        } finally {
          mutations -= 1;
          revision += 1;
        }
      }
    });

    // Selector de candidatos
    auditionSelect.addEventListener("change", () => selectAudition(auditionSelect.value));

    // Filtros por estado
    filtersBox.addEventListener("click", (event) => {
      const button = event.target.closest("[data-filter]");
      if (!button) return;
      statusFilter = button.dataset.filter;
      renderFilters();
      renderCandidates();
    });

    // Cambio de estado de un candidato (con confirmación al aceptar o rechazar)
    candidateList.addEventListener("change", async (event) => {
      const select = event.target.closest("[data-status-for]");
      if (!select) return;

      const id = select.dataset.statusFor;
      const next = select.value;
      const candidate = Data.getCandidate(id);
      if (!candidate || candidate.status === next) return;

      if (next === "accepted" || next === "rejected") {
        const verb = next === "accepted" ? "aceptar" : "rechazar";
        if (!window.confirm(`¿Deseas ${verb} la postulación de ${candidate.name}?`)) {
          select.value = candidate.status;
          return;
        }
      }

      const errorMessage = $("#audition-status-error");
      select.disabled = true;
      mutations += 1;
      revision += 1;
      try {
        await App.postApplication(candidate, { status: next });
        Data.setCandidateStatus(id, next);
        errorMessage.hidden = true;
        renderAll();
      } catch (error) {
        select.value = candidate.status;
        errorMessage.textContent = error.message;
        errorMessage.hidden = false;
      } finally {
        mutations -= 1;
        revision += 1;
        select.disabled = false;
      }
    });

    // Abrir el detalle del candidato
    candidateList.addEventListener("click", (event) => {
      const button = event.target.closest("[data-view-candidate]");
      if (button) openCandidate(button.dataset.viewCandidate);
    });

    // Diálogo: estrellas
    dialogBody.addEventListener("click", (event) => {
      const star = event.target.closest("[data-star]");
      if (!star) return;
      const value = Number(star.dataset.star);
      // Pulsar de nuevo la calificación actual la quita
      dialogRating = dialogRating === value ? 0 : value;
      paintRating();
    });

    dialog.querySelectorAll("[data-close-dialog]").forEach((button) => {
      button.addEventListener("click", closeDialog);
    });
    dialogSave.addEventListener("click", saveDialog);
    dialog.addEventListener("click", (event) => {
      if (event.target === dialog) closeDialog();
    });
	
    dialog.addEventListener("close", () => {
      document.body.classList.remove("modal-open");
      dialogCandidateId = null;
    });
  }

  // ---------------------------------------------------------------------
  // Arranque
  // ---------------------------------------------------------------------
  function pickInitialAudition() {
    const auditions = Data.getAuditions();
    if (auditions.length === 0) return null;

    // Permite abrir una convocatoria concreta: dashboard.jsp?audition=ID
    const requested = new URLSearchParams(window.location.search).get("audition");
    if (requested && auditions.some((audition) => audition.id === requested)) return requested;

    // Si no, la primera que ya tenga candidatos; si ninguna, la primera de la lista
    const withCandidates = auditions.find((audition) => Data.getCandidateStats(audition.id).total > 0);
    return (withCandidates || auditions[0]).id;
  }

  function init() {
    if (actorView) actorView.hidden = true;
    producerView.hidden = false;

    const server = document.querySelector("#producer-server-data");
    if (server && JSON.parse(server.textContent).error) {
      $("#audition-status-error").textContent = "No se pudieron cargar las convocatorias y postulaciones. Intenta de nuevo.";
      $("#audition-status-error").hidden = false;
    }
    renderSubscriptionNotice();
    selectedId = pickInitialAudition();
    bindEvents();
    renderAll();
    $("#refresh-candidates").addEventListener("click", () => refreshCandidates(true));
    window.addEventListener("focus", () => refreshCandidates());
    document.addEventListener("visibilitychange", () => {
      if (!document.hidden) refreshCandidates();
    });
    window.setInterval(() => refreshCandidates(), 15000);
    refreshCandidates();
  }

  init();
})();
