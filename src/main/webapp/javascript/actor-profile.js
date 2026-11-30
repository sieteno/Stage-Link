(() => {
  "use strict";

  const App = window.StageLinkApp;
  const form = document.querySelector("#profile-form");
  const data = document.querySelector("#actor-profile-data");
  if (!App || App.getRole() !== "actor" || !form || !data) return;

  const profile = JSON.parse(data.textContent);
  const history = profile.workHistory || [];
  const message = document.querySelector("#profile-message");
  const list = document.querySelector("#work-history-list");
  const fileInput = document.querySelector("#profile-avatar-input");
  const saveButton = form.querySelector('[type="submit"]');
  const historyFields = {
    production: "historyProduction", company: "historyCompany", role: "historyRole",
    year: "historyYear", description: "historyDescription"
  };
  let readingPhoto = Promise.resolve();

  function showMessage(text, type = "success") {
    message.textContent = text;
    message.dataset.type = type;
    message.hidden = false;
    message.scrollIntoView({ behavior: "smooth", block: "center" });
  }

  function avatarContent(node, name, avatar) {
    node.replaceChildren();
    if (avatar) {
      const image = document.createElement("img");
      image.src = avatar;
      image.alt = "";
      node.append(image);
    } else {
      node.textContent = name.trim().split(/\s+/).slice(0, 2).map(word => word[0] || "").join("").toUpperCase();
    }
  }

  function paintPreview() {
    const name = form.elements.displayName.value;
    document.querySelector("#profile-preview-name").textContent = name;
    avatarContent(document.querySelector("#profile-avatar-preview"), name, form.elements.avatar.value);
  }

  function renderHistory() {
    form.elements.workHistoryJson.value = JSON.stringify(history);
    list.replaceChildren();
    if (!history.length) {
      const empty = document.createElement("p");
      empty.className = "form-note";
      empty.textContent = "Aún no has agregado experiencia profesional.";
      list.append(empty);
    }
    history.forEach((item, index) => {
      const card = document.createElement("article");
      card.className = "card management-card";
      const content = document.createElement("div");
      const title = document.createElement("h3");
      title.textContent = item.production;
      const detail = document.createElement("p");
      detail.textContent = [item.company, item.role, item.year].filter(Boolean).join(" · ");
      const description = document.createElement("p");
      description.textContent = item.description || "";
      content.append(title, detail, description);
      const remove = document.createElement("button");
      remove.className = "button secondary small";
      remove.type = "button";
      remove.textContent = "Quitar";
      remove.setAttribute("aria-label", "Quitar experiencia: " + item.production);
      remove.addEventListener("click", () => {
        history.splice(index, 1);
        renderHistory();
      });
      card.append(content, remove);
      list.append(card);
    });
  }

  function addExperience() {
    const entry = Object.fromEntries(Object.entries(historyFields).map(([key, name]) => [key, form.elements[name].value.trim()]));
    if (!Object.values(entry).some(Boolean)) return true;
    if (!entry.production) {
      showMessage("Escribe el nombre de la producción antes de agregar la experiencia.", "error");
      form.elements.historyProduction.focus();
      return false;
    }
    if (!form.elements.historyYear.reportValidity()) return false;
    if (history.length >= 100) {
      showMessage("Puedes registrar hasta 100 experiencias.", "error");
      return false;
    }
    history.push(entry);
    Object.values(historyFields).forEach(name => { form.elements[name].value = ""; });
    renderHistory();
    return true;
  }

  fileInput.addEventListener("change", () => {
    const file = fileInput.files?.[0];
    if (!file) return;
    if (!["image/png", "image/jpeg", "image/webp"].includes(file.type) || file.size > 512000) {
      showMessage("Elige una imagen PNG, JPG o WebP de hasta 500 KB.", "error");
      fileInput.value = "";
      return;
    }
    readingPhoto = new Promise(resolve => {
      const reader = new FileReader();
      reader.onload = () => {
        form.elements.avatar.value = reader.result;
        paintPreview();
        resolve();
      };
      reader.onerror = () => {
        showMessage("No se pudo leer la foto. Vuelve a seleccionarla.", "error");
        fileInput.value = "";
        resolve();
      };
      reader.readAsDataURL(file);
    });
  });

  document.querySelector("#add-work-history").addEventListener("click", addExperience);
  form.elements.displayName.addEventListener("input", paintPreview);
  form.addEventListener("submit", async event => {
    event.preventDefault();
    if (saveButton.disabled || !form.reportValidity() || !addExperience()) return;
    saveButton.disabled = true;
    saveButton.textContent = "Guardando…";
    try {
      await readingPhoto;
      const response = await fetch(form.action, {
        method: "POST", credentials: "same-origin", headers: { Accept: "application/json" },
        body: new URLSearchParams(new FormData(form))
      });
      const result = await response.json();
      if (!response.ok || !result.ok) throw new Error(result.message || "No se pudo guardar el perfil.");
      const name = form.elements.displayName.value.trim();
      document.body.dataset.sessionName = name;
      document.body.dataset.sessionAvatar = form.elements.avatar.value ? "avatar" : "";
      const sidebarName = document.querySelector(".side-profile strong");
      if (sidebarName) sidebarName.textContent = name;
      const sidebarAvatar = document.querySelector(".side-profile .avatar");
      if (sidebarAvatar) avatarContent(sidebarAvatar, name, form.elements.avatar.value);
      showMessage(result.message);
    } catch (error) {
      showMessage(error instanceof SyntaxError ? "No se pudo guardar. Vuelve a iniciar sesión e inténtalo de nuevo." : error.message, "error");
    } finally {
      saveButton.disabled = false;
      saveButton.textContent = "Guardar cambios";
    }
  });

  paintPreview();
  renderHistory();
})();
