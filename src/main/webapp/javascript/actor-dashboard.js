(() => {
  "use strict";
  const App = window.StageLinkApp;
  const button = document.querySelector("#refresh-applications");
  if (!App || App.getRole() !== "actor" || !button) return;
  const error = document.querySelector("#actor-state-error");
  const esc = App.escapeHtml;
  let pending = false;
  let snapshot = "";
  async function refresh(manual = false) {
    if (pending || document.hidden) return;
    pending = true;
    button.disabled = true;
    try {
      const response = await fetch("actor-state.jsp", { credentials: "same-origin", cache: "no-store" });
      const state = await response.json();
      if (!response.ok || state.error) throw new Error(state.error || "No se pudieron cargar tus postulaciones.");
      const next = JSON.stringify(state);
      if (next !== snapshot) {
        snapshot = next;
        const counts = [["Postulaciones",state.applications.length],...Object.entries(state.statuses).map(([id,label]) => [label,state.applications.filter(item => item.status === id).length])];
        document.querySelector("#application-stats").innerHTML = counts.map(([label,count]) =>
          '<div class="card stat-card"><strong>' + count + '</strong><span>' + esc(label) + '</span></div>').join("");
        document.querySelector("#application-list").innerHTML = state.applications.map(item =>
          '<article class="card application-card"><div><h3>' + esc(item.title) + '</h3><p>Rol ' + esc(item.roleName) +
          '</p><p>Enviada el ' + esc(item.appliedAt) + '</p><span class="badge">' + esc(state.statuses[item.status] || item.status) +
          '</span></div><a class="button secondary small" href="audition.jsp?id=' + encodeURIComponent(item.auditionId) + '">Ver convocatoria</a></article>'
        ).join("") || '<div class="empty-state card panel"><h2>Aún no tienes postulaciones</h2><p>Elige una convocatoria y postúlate a un rol.</p></div>';
      }
      error.textContent = manual ? "Estados actualizados." : "";
      error.dataset.type = "success";
      error.hidden = !manual;
    } catch (failure) {
      error.textContent = "No se pudieron actualizar los estados. Pulsa Actualizar estado para intentarlo de nuevo.";
      error.dataset.type = "error";
      error.hidden = false;
    } finally { pending = false; button.disabled = false; }
  }
  button.addEventListener("click", () => refresh(true));
  window.addEventListener("focus", () => refresh());
  document.addEventListener("visibilitychange", () => { if (!document.hidden) refresh(); });
  window.setInterval(() => refresh(),15000);
  refresh();
})();
