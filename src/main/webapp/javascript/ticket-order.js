(() => {
  "use strict";
  const form=document.querySelector("#ticket-selection-form");
  if (!form) return;
  const inputs=Array.from(form.querySelectorAll(".ticket-quantity:not(:disabled)"));
  const button=document.querySelector("#ticket-continue");
  const count=document.querySelector("#ticket-count");
  const total=document.querySelector("#ticket-total");
  const hint=document.querySelector("#ticket-selection-error");
  function paint() {
    let quantity=0,cents=0,valid=true;
    inputs.forEach(input => {
      const value=input.valueAsNumber;
      if (!Number.isInteger(value) || value<0 || !input.checkValidity()) { valid=false; return; }
      quantity+=value; cents+=value*Number(input.dataset.priceCents);
    });
    count.textContent=quantity;
    total.textContent="B/. "+(cents/100).toFixed(2);
    button.disabled=!valid || quantity<1 || quantity>10;
    hint.textContent=!valid ? "Revisa las cantidades disponibles por zona." : quantity>10 ? "Puedes comprar hasta diez entradas por operación." : quantity===0 ? "Selecciona entre una y diez entradas." : "Los lugares se confirmarán al aprobar el pago de prueba.";
  }
  inputs.forEach(input => input.addEventListener("input",paint));
  inputs.forEach(input => input.addEventListener("change",paint));
  form.addEventListener("submit",event => { paint(); if (button.disabled) event.preventDefault(); });
  paint();
})();
