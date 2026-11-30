(() => {
  "use strict";
  const App = window.StageLinkApp;
  const parse = (id, fallback) => {
    try { return JSON.parse(document.querySelector(id)?.textContent || "null") || fallback; }
    catch { return fallback; }
  };
  const state = parse("#producer-server-data", { auditions: [], candidates: [] });
  let account = parse("#producer-account-data", { company: {}, subscription: null, plans: [] });
  const clone = value => value == null ? null : JSON.parse(JSON.stringify(value));
  const APPLICATION_STATUS = { pending: "Pendiente", shortlisted: "En preselección", accepted: "Aceptada", rejected: "Rechazada" };
  const AUDITION_STATUS = { draft: "Borrador", published: "Publicada", closed: "Cerrada" };
  const COMPENSATION = { paid: "Remunerado", "ad-honorem": "Proyecto ad honorem", experience: "Intercambio de experiencia" };

  // Recupera únicamente roles antiguos del mismo usuario; los datos vigentes vienen del servidor.
  function recoverRoles(auditions, previous) {
    auditions.forEach(item => {
      const old = previous.find(entry => entry.id === item.id);
      if (!item.rolesStored && old?.roles?.length) {
        item.roles = old.roles;
        item.materials = old.materials || [];
      }
    });
  }
  try {
    const legacy = JSON.parse(localStorage.getItem(App.storageKey("stagelink.producer.auditions")) || "[]");
    if (Array.isArray(legacy)) recoverRoles(state.auditions, legacy);
  } catch { /* El servidor no depende del almacenamiento del navegador. */ }

  function replaceServerState(incoming) {
    if (incoming.error || !Array.isArray(incoming.auditions) || !Array.isArray(incoming.candidates)) {
      throw new Error("No se pudieron leer las postulaciones del servidor.");
    }
    recoverRoles(incoming.auditions, state.auditions);
    state.auditions = incoming.auditions;
    state.candidates = incoming.candidates;
    if ("subscription" in incoming) account.subscription = incoming.subscription;
  }
  async function changeSubscription(action, planId = "") {
    const response = await fetch("account-state.jsp", {
      method: "POST", credentials: "same-origin", headers: { Accept: "application/json" },
      body: new URLSearchParams({ action, planId, csrf: document.body.dataset.csrf })
    });
    const result = await response.json().catch(() => null);
    if (!response.ok || !result || result.error) throw new Error(result?.error || "No se pudo guardar la suscripción. Intenta de nuevo.");
    account = result;
    window.dispatchEvent(new CustomEvent("stagelink:subscription-changed"));
    return clone(account.subscription);
  }
  function getSubscription() { return clone(account.subscription); }
  function hasActiveSubscription() {
    const current = account.subscription;
    return Boolean(current?.active && new Date(current.renewsAt).getTime() > Date.now());
  }
  function getAuditions() { return clone(state.auditions); }
  function getAudition(id) { return clone(state.auditions.find(item => item.id === id) || null); }
  function saveAudition(incoming) {
    if (!incoming.id?.startsWith("db-")) throw new Error("La convocatoria no se guardó en el servidor.");
    const previous = state.auditions.find(item => item.id === incoming.id);
    const saved = { status: "published", materials: [], ...previous, ...clone(incoming) };
    state.auditions = [saved, ...state.auditions.filter(item => item.id !== incoming.id)];
    return clone(saved);
  }
  function setAuditionStatus(id, status) {
    const item = state.auditions.find(entry => entry.id === id);
    if (!item || !AUDITION_STATUS[status]) return null;
    item.status = status;
    return clone(item);
  }
  function getCandidates(auditionId) {
    return clone(auditionId ? state.candidates.filter(item => item.auditionId === auditionId) : state.candidates);
  }
  function getCandidate(id) { return clone(state.candidates.find(item => item.id === id) || null); }
  function updateCandidate(id, values) {
    const item = state.candidates.find(entry => entry.id === id);
    if (!item) return null;
    Object.assign(item, values);
    return clone(item);
  }
  function getCandidateStats(id) {
    const result = { total: 0, pending: 0, shortlisted: 0, accepted: 0, rejected: 0 };
    getCandidates(id).forEach(item => {
      result.total++;
      if (result[item.status] !== undefined) result[item.status]++;
    });
    return result;
  }
  function formatDate(value) {
    if (!value) return "Sin definir";
    const match = /^(\d{4})-(\d{2})-(\d{2})/.exec(String(value));
    const date = match ? new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3])) : new Date(value);
    return Number.isNaN(date.getTime()) ? "Sin definir" : date.toLocaleDateString("es-PA", { day: "numeric", month: "long", year: "numeric" });
  }
  window.StageLinkProducer = {
    APPLICATION_STATUS, AUDITION_STATUS, COMPENSATION,
    getAuditions, getAudition, saveAudition, setAuditionStatus,
    getCandidates, getCandidate, getCandidateStats, replaceServerState,
    setCandidateStatus: (id, status) => updateCandidate(id, { status }),
    setCandidateRating: (id, rating) => updateCandidate(id, { rating }),
    setCandidateNote: (id, note) => updateCandidate(id, { note }),
    getCompany: () => clone(account.company || {}),
    getSubscription, hasActiveSubscription,
    getPlans: () => clone(account.plans || []),
    getPlan: id => clone(account.plans?.find(plan => plan.id === id) || null),
    activateSubscription: id => changeSubscription("activate", id),
    cancelSubscription: () => changeSubscription("cancel"),
    formatDate, formatPrice: value => "B/. " + Number(value).toFixed(2),
    parseRequirements: text => String(text || "").split(/\r?\n/).map(item => item.trim()).filter(Boolean)
  };
})();
