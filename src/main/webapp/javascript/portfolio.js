(() => {
  "use strict";
  const form = document.querySelector("#upload-form");
  if (!form) return;
  const input = document.querySelector("#material-file");
  const drop = document.querySelector("#drop-zone");
  const label = document.querySelector("#selected-file");
  const clear = document.querySelector("#clear-material-file");
  const message = document.querySelector("#portfolio-message");
  const progress = document.querySelector("#upload-progress");
  const bar = document.querySelector("#upload-progress-bar");
  let uploading = false;
  function error(text) {
    message.textContent = text;
    message.dataset.type = "error";
    message.hidden = false;
    message.scrollIntoView({ block: "center" });
  }
  function selected() {
    const file = input.files?.[0];
    if (file && file.size > 10 * 1024 * 1024) {
      input.value = "";
      error("El archivo debe pesar como máximo 10 MB. Para archivos más grandes utiliza un enlace.");
      return selected();
    }
    label.hidden = !file;
    clear.hidden = !file;
    if (!file) return;
    label.textContent = file.name + " · " + Math.max(1,Math.round(file.size/1024)) + " KB";
    form.elements.type.value = /\.(png|jpg|jpeg|webp|gif)$/i.test(file.name) ? "image" : /\.(mp4|webm)$/i.test(file.name) ? "video" : "document";
    if (!form.elements.name.value.trim()) form.elements.name.value = file.name.replace(/\.[^.]+$/, "").slice(0,200);
  }
  drop.addEventListener("click", () => input.click());
  input.addEventListener("change", selected);
  clear.addEventListener("click", () => { input.value = ""; selected(); });
  drop.addEventListener("dragover", event => { event.preventDefault(); drop.classList.add("is-dragging"); });
  drop.addEventListener("dragleave", () => drop.classList.remove("is-dragging"));
  drop.addEventListener("drop", event => {
    event.preventDefault();
    drop.classList.remove("is-dragging");
    if (event.dataTransfer.files.length) { input.files = event.dataTransfer.files; selected(); }
  });
  form.addEventListener("submit", event => {
    event.preventDefault();
    if (uploading || !form.reportValidity()) return;
    if (Boolean(input.files?.length) === Boolean(form.elements.externalUrl.value.trim())) {
      error("Elige un archivo o un enlace externo, uno de los dos.");
      return;
    }
    uploading = true;
    const submit = form.querySelector('[type="submit"]');
    submit.disabled = true;
    submit.textContent = "Guardando…";
    message.hidden = true;
    progress.hidden = false;
    bar.style.width = "0%";
    const request = new XMLHttpRequest();
    request.open("POST", form.getAttribute("action"));
    request.setRequestHeader("Accept","application/json");
    request.upload.addEventListener("progress", event => {
      if (!event.lengthComputable) return;
      const percent = Math.round(event.loaded / event.total * 100);
      bar.style.width = percent + "%";
      progress.setAttribute("aria-valuenow",percent);
    });
    function failed(text) {
      uploading = false;
      submit.disabled = false;
      submit.textContent = "Guardar material";
      progress.hidden = true;
      error(text);
    }
    request.addEventListener("load", () => {
      let result;
      try { result = JSON.parse(request.responseText); } catch { failed("No se pudo guardar. Vuelve a iniciar sesión si la sesión venció."); return; }
      if (request.status < 200 || request.status >= 300 || !result.ok) { failed(result.message || "No se pudo guardar el material."); return; }
      window.location.href = "portfolio.jsp?saved=1";
    });
    request.addEventListener("error", () => failed("No se pudo conectar. Conservamos el archivo y los datos para que puedas volver a intentarlo."));
    request.send(new FormData(form));
  });
  document.querySelectorAll(".delete-material-form").forEach(removeForm => removeForm.addEventListener("submit", event => {
    if (!window.confirm("¿Quitar este material del portafolio? Las postulaciones ya enviadas conservarán sus materiales.")) event.preventDefault();
  }));
})();
