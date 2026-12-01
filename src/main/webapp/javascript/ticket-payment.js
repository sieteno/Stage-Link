(() => {
  "use strict";
  const form=document.querySelector("#ticket-payment-form");
  if (!form) return;
  const button=document.querySelector("#ticket-pay");
  const error=document.querySelector("#ticket-payment-error");
  const original=button.textContent;
  form.addEventListener("submit",async event => {
    event.preventDefault();
    if (button.disabled || !form.reportValidity()) return;
    button.disabled=true; button.textContent="Confirmando compra…"; error.hidden=true;
    try {
      const response=await fetch(form.getAttribute("action"),{
        method:"POST",credentials:"same-origin",headers:{Accept:"application/json"},
        body:new URLSearchParams(new FormData(form))
      });
      const result=await response.json().catch(() => null);
      if (!response.ok || !result?.ok) throw new Error(result?.message || "No se pudo confirmar. Revisa Mis entradas o vuelve a abrir tu selección.");
      window.location.href=result.redirect;
    } catch (failure) {
      error.textContent=failure.message; error.hidden=false; error.scrollIntoView({block:"center"});
      button.disabled=false; button.textContent=original;
    }
  });
})();
