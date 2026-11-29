(() => {
  "use strict";

  const dialog = document.querySelector("#application-dialog");
  if (!dialog) return;
  const form = dialog.querySelector("form");
  const roleField = form.elements.roleId;

  document.querySelectorAll("[data-apply-role]").forEach((button) => {
    button.addEventListener("click", () => {
      roleField.value = button.dataset.applyRole;
      dialog.showModal();
    });
  });
  dialog.querySelectorAll("[data-close-dialog]").forEach((button) => {
    button.addEventListener("click", () => dialog.close());
  });
  dialog.addEventListener("click", (event) => {
    if (event.target === dialog) dialog.close();
  });
  form.addEventListener("submit", () => {
    const button = form.querySelector('[type="submit"]');
    button.disabled = true;
    button.textContent = "Enviando…";
  });
})();
