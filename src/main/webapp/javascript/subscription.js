(() => {
  "use strict";
  const App = window.StageLinkApp;
  const Data = window.StageLinkProducer;
  const flow = document.querySelector("#subscription-flow");
  if (!App || !Data || !flow || App.getRole() !== "producer") return;
  const esc = App.escapeHtml;
  const steps = Array.from(flow.querySelectorAll(".form-step"));
  const active = document.querySelector("#subscription-active");
  const form = document.querySelector("#payment-form");
  const button = document.querySelector("#pay-submit");
  const errorBox = document.querySelector("#pay-error");
  let selected = null;
  const text = (selector, value) => { const node = document.querySelector(selector); if (node) node.textContent = value; };
  function step(index) {
    steps.forEach((node, i) => { node.hidden = i !== index; });
    flow.querySelectorAll(".step").forEach((node, i) => {
      node.classList.toggle("is-active", i === index);
      node.classList.toggle("is-complete", i < index);
      if (i === index) node.setAttribute("aria-current", "step"); else node.removeAttribute("aria-current");
    });
    const heading = steps[index].querySelector("h2");
    if (heading) { heading.tabIndex = -1; heading.focus(); }
  }
  function render() {
    const sub = Data.getSubscription();
    active.hidden = !Data.hasActiveSubscription();
    flow.hidden = Data.hasActiveSubscription();
    if (!active.hidden) {
      text("#active-summary", sub.planName + " de prueba activo hasta el " + Data.formatDate(sub.renewsAt) + ". Sin cobros ni renovación automática.");
      return;
    }
    document.querySelector("#plan-grid").innerHTML = Data.getPlans().map(plan =>
      '<article class="plan-card"><h3>' + esc(plan.name) + '</h3><p>Precio de referencia: ' + esc(Data.formatPrice(plan.price)) + ' ' + esc(plan.period) +
      '</p><p>Activación de prueba gratuita.</p><ul>' + plan.features.map(feature => '<li>' + esc(feature) + '</li>').join("") +
      '</ul><button class="button" type="button" data-select-plan="' + esc(plan.id) + '">Elegir ' + esc(plan.name) + '</button></article>'
    ).join("");
    step(0);
  }
  document.querySelector("#plan-grid").addEventListener("click", event => {
    const target = event.target.closest("[data-select-plan]");
    if (!target) return;
    selected = Data.getPlan(target.dataset.selectPlan);
    text("#summary-plan", selected.name);
    text("#summary-period", selected.months === 1 ? "1 mes" : "12 meses");
    text("#summary-price", Data.formatPrice(selected.price));
    text("#summary-total", "B/. 0.00");
    errorBox.hidden = true;
    step(1);
  });
  flow.querySelectorAll("[data-prev-step]").forEach(node => node.addEventListener("click", () => step(0)));
  form.addEventListener("submit", async event => {
    event.preventDefault();
    if (!selected || button.disabled) return;
    button.disabled = true;
    errorBox.hidden = true;
    document.querySelector("#pay-processing").hidden = false;
    document.querySelector("#pay-success").hidden = true;
    step(2);
    try {
      const sub = await Data.activateSubscription(selected.id);
      text("#receipt-plan", sub.planName);
      text("#receipt-amount", "B/. 0.00");
      text("#receipt-card", "No se ha realizado ningún cobro");
      text("#receipt-ref", sub.reference);
      text("#receipt-renews", Data.formatDate(sub.renewsAt));
      document.querySelector("#pay-processing").hidden = true;
      document.querySelector("#pay-success").hidden = false;
    } catch (error) {
      step(1);
      errorBox.textContent = error.message;
      errorBox.hidden = false;
    } finally { button.disabled = false; }
  });
  document.querySelector("#cancel-active-subscription").addEventListener("click", async event => {
    if (!window.confirm("¿Cancelar tu suscripción de prueba?")) return;
    const target = event.currentTarget;
    target.disabled = true;
    try { await Data.cancelSubscription(); render(); }
    catch (error) { text("#subscription-message", error.message); document.querySelector("#subscription-message").hidden = false; }
    finally { target.disabled = false; }
  });
  render();
})();
