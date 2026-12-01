(() => {
  "use strict";
  const form=document.querySelector("#show-form");
  if (!form) return;
  const zones=document.querySelector("#show-zones");
  const add=document.querySelector("#add-show-zone");
  const save=document.querySelector("#save-show");
  const template=document.querySelector("#zone-template");
  const snapshot=() => new URLSearchParams(new FormData(form)).toString();
  const initial=snapshot();
  let saving=false;
  function paint() {
    const rows=Array.from(zones.querySelectorAll(".zone-editor-row"));
    add.disabled=rows.length>=10;
    rows.forEach(row => { row.querySelector("[data-remove-zone]").disabled=rows.length===1 || Number(row.dataset.sold)>0; });
  }
  add.addEventListener("click",() => {
    if (zones.children.length>=10) return;
    const row=template.content.cloneNode(true);
    zones.append(row); paint(); zones.lastElementChild.querySelector('[name="zoneName"]').focus();
  });
  zones.addEventListener("click",event => {
    const button=event.target.closest("[data-remove-zone]");
    if (!button || button.disabled) return;
    button.closest(".zone-editor-row").remove(); paint();
  });
  document.querySelectorAll("#cancel-show,#discard-show").forEach(link => link.addEventListener("click",event => {
    if (snapshot()!==initial && !window.confirm("¿Descartar los cambios de esta función?")) event.preventDefault();
  }));
  form.addEventListener("submit",event => {
    if (saving || !form.reportValidity()) { event.preventDefault(); return; }
    saving=true; save.disabled=true; save.textContent="Guardando función…";
  });
  paint();
})();
