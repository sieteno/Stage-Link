(() => {
  "use strict";
  const App = window.StageLinkApp;
  const Data = window.StageLinkProducer;
  const form = document.querySelector("#profile-form");
  if (!App || !Data || !form || App.getRole() !== "producer") return;
  const message = document.querySelector("#profile-message");
  const preview = document.querySelector("#profile-avatar-preview");
  const fileInput = document.querySelector("#profile-avatar-input");
  const card = document.querySelector("#subscription-card");
  const saveButton = form.querySelector('[type="submit"]');
  const esc = App.escapeHtml;
  let photoReady = Promise.resolve();
  document.querySelector("#actor-fields").hidden = true;
  document.querySelector("#producer-fields").hidden = false;
  document.querySelector("#subscription-section").hidden = false;
  document.querySelector("#company-approval").textContent = "Cuenta de productora activa.";
  document.querySelector("#account-type-description").textContent = "Gestiona candidatos y publica convocatorias con una suscripción activa.";

  function show(text, type = "success") {
    message.textContent = text;
    message.dataset.type = type;
    message.hidden = false;
    message.scrollIntoView({ behavior: "smooth", block: "center" });
  }
  function avatarHtml() {
    return form.elements.avatar.value
      ? '<img src="' + esc(form.elements.avatar.value) + '" alt="">'
      : esc(form.elements.displayName.value.trim().split(/\s+/).slice(0, 2).map(word => word[0] || "").join("").toUpperCase());
  }
  function paint() {
    document.querySelector("#profile-preview-name").textContent = form.elements.displayName.value;
    preview.innerHTML = avatarHtml();
  }
  function renderSubscription() {
    const sub = Data.getSubscription();
    if (Data.hasActiveSubscription()) {
      card.innerHTML = '<h3>' + esc(sub.planName) + '</h3><p>Suscripción de prueba activa hasta el ' +
        esc(Data.formatDate(sub.renewsAt)) + '.</p><p>No se realizan cobros ni renovaciones automáticas.</p>' +
        '<p>Referencia: ' + esc(sub.reference) + '</p><div class="form-actions">' +
        '<a class="button secondary small" href="create-audition.jsp">Crear convocatoria</a>' +
        '<button class="button danger small" type="button" data-cancel-subscription>Cancelar suscripción</button></div>';
    } else {
      card.innerHTML = '<p>Activa un plan de prueba para publicar convocatorias. Puedes gestionar las postulaciones recibidas.</p>' +
        '<a class="button small" href="subscription.jsp">Ver planes y suscribirme</a>';
    }
  }
  fileInput.addEventListener("change", () => {
    const file = fileInput.files?.[0];
    if (!file) return;
    if (!["image/png", "image/jpeg", "image/webp"].includes(file.type) || file.size > 512000) {
      fileInput.value = "";
      show("Elige una imagen PNG, JPG o WebP de hasta 500 KB.", "error");
      return;
    }
    photoReady = new Promise(resolve => {
      const reader = new FileReader();
      reader.onload = () => { form.elements.avatar.value = reader.result; paint(); resolve(); };
      reader.onerror = () => { show("No se pudo leer la foto.", "error"); resolve(); };
      reader.readAsDataURL(file);
    });
  });
  form.elements.displayName.addEventListener("input", paint);
  form.addEventListener("submit", async event => {
    event.preventDefault();
    if (saveButton.disabled || !form.reportValidity()) return;
    saveButton.disabled = true;
    saveButton.textContent = "Guardando…";
    try {
      await photoReady;
      const response = await fetch(form.action, {
        method: "POST", credentials: "same-origin", headers: { Accept: "application/json" },
        body: new URLSearchParams(new FormData(form))
      });
      const result = await response.json().catch(() => null);
      if (!response.ok || !result?.ok) throw new Error(result?.message || "No se pudo guardar el perfil.");
      document.body.dataset.sessionName = form.elements.displayName.value.trim();
      document.body.dataset.sessionAvatar = form.elements.avatar.value ? "avatar" : "";
      const name = document.querySelector(".side-profile strong");
      const avatar = document.querySelector(".side-profile .avatar");
      if (name) name.textContent = form.elements.displayName.value.trim();
      if (avatar) avatar.innerHTML = avatarHtml();
      show(result.message);
    } catch (error) { show(error.message, "error"); }
    finally { saveButton.disabled = false; saveButton.textContent = "Guardar cambios"; }
  });
  card.addEventListener("click", async event => {
    const button = event.target.closest("[data-cancel-subscription]");
    if (!button || !window.confirm("¿Cancelar la suscripción de prueba? Podrás seguir gestionando candidatos.")) return;
    button.disabled = true;
    try { await Data.cancelSubscription(); show("Suscripción cancelada."); }
    catch (error) { show(error.message, "error"); button.disabled = false; }
  });
  window.addEventListener("stagelink:subscription-changed", renderSubscription);
  renderSubscription();
  paint();
})();
