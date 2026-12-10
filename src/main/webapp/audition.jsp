<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="stagelink.Casting,stagelink.Database,stagelink.Web,stagelink.ActorProfile,stagelink.ApplicationRequirements,java.sql.*,java.util.*" %>
<%
    Casting.Audition audition = null;
    List<Casting.Material> portfolio = List.of();
    Set<String> applied = Set.of();
    Map<String,List<String>> requirementFailures = new HashMap<>();
    String loadError = "";
    int userId = Web.userId(session);
    boolean isSaved = false;
    boolean actor = userId > 0 && !Web.producer(session);
    try {
        int id = Integer.parseInt(Web.field(request, "id"));
        try (Connection conn = Database.open()) {
            audition = Casting.find(conn, id);
            if (userId > 0) isSaved = stagelink.Catalog.saved(conn,userId).contains(id);
            if (audition != null && actor) {
                portfolio = Casting.portfolio(conn, userId);
                applied = Casting.appliedRoles(conn, id, userId);
                ActorProfile profile = Casting.applicantProfile(conn, userId);
                for (Casting.Role role : audition.roles()) {
                    requirementFailures.put(role.id(), ApplicationRequirements.missing(role, profile));
                }
            }
        }
        if (audition == null) {
            response.setStatus(404);
            loadError = "No encontramos esta convocatoria.";
        }
    } catch (NumberFormatException error) {
        response.setStatus(404);
        loadError = "No encontramos esta convocatoria.";
    } catch (IllegalArgumentException error) {
        response.setStatus(403);
        loadError = error.getMessage();
    } catch (SQLException error) {
        application.log("No se pudo cargar la convocatoria.", error);
        response.setStatus(503);
        loadError = "No se pudo cargar la convocatoria. Intenta de nuevo.";
    }
    String message = (String) session.getAttribute("applicationMessage");
    String messageType = (String) session.getAttribute("applicationMessageType");
    session.removeAttribute("applicationMessage");
    session.removeAttribute("applicationMessageType");
    boolean accepting = audition != null && audition.accepting();
    boolean canApply = accepting && actor;
    boolean hasAvailableRole = false;
    if (audition != null) {
        for (Casting.Role role : audition.roles()) {
            if (!applied.contains(role.id()) && requirementFailures.getOrDefault(role.id(), List.of()).isEmpty()) hasAvailableRole = true;
        }
    }
%>
<!doctype html>
<html lang="es">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <meta name="description" content="Consulta la convocatoria, elige un rol y envía tu postulación en StageLink.">
  <title>Detalle de convocatoria · StageLink</title>
  <link rel="stylesheet" href="${pageContext.request.contextPath}/css/styles.css">
  <script src="${pageContext.request.contextPath}/javascript/app.js" defer></script>
  <script src="${pageContext.request.contextPath}/javascript/audition.js" defer></script>
</head>
<body data-page="audition" <%= Web.shellAttributes(session) %>>
  <a class="skip-link" href="#main-content">Saltar al contenido</a>
  <div class="app-frame">
    <aside class="sidebar" id="sidebar"></aside>
    <div class="main-column">
      <header class="topbar" id="topbar"></header>
      <main class="content" id="main-content">
<% if (!loadError.isEmpty()) { %>
        <section class="card panel empty-state">
          <h1><%= Web.html(loadError) %></h1>
          <a class="button secondary" href="feed.jsp">Volver a audiciones</a>
        </section>
<% } else { %>
        <div class="page-heading">
          <div>
            <div class="badge-row">
              <span class="badge"><%= Web.html(audition.type()) %></span>
              <span class="badge"><%= accepting ? "Postulaciones abiertas" : "Postulaciones cerradas" %></span>
            </div>
            <h1><%= Web.html(audition.title()) %></h1>
<% if (audition.company() != null) { %>
            <p><%= Web.html(audition.company()) %></p>
<% } %>
          </div>
          <div class="heading-actions"><a class="button secondary" href="feed.jsp">Volver a audiciones</a>
          <% if (userId > 0) { %><form action="saved-audition.jsp" method="POST">
          <%= Web.csrfInput(session) %><input type="hidden" name="id" value="<%= audition.id() %>"><input type="hidden" name="action" value="<%= isSaved ? "remove" : "save" %>"><input type="hidden" name="returnTo" value="audition.jsp?id=<%= audition.id() %>">
          <button class="button secondary" type="submit" aria-pressed="<%= isSaved %>"><%= isSaved ? "Quitar de guardadas" : "Guardar convocatoria" %></button></form><% } %></div>
        </div>
<% if (message != null) { %>
        <p class="auth-message" role="status" data-type="<%= Web.html(messageType) %>"><%= Web.html(message) %></p>
<% } %>
        <div class="detail-layout" id="audition-detail">
          <section class="card panel detail-copy">
            <div class="detail-section">
              <h2>Sobre la convocatoria</h2>
              <p style="white-space: pre-line"><%= Web.html(audition.description()) %></p>
            </div>
            <div class="detail-section">
              <h2>Requisitos generales</h2>
              <p style="white-space: pre-line"><%= Web.html(audition.requirements() == null || audition.requirements().isBlank()
                    ? "Sin requisitos adicionales." : audition.requirements()) %></p>
            </div>
            <div class="detail-section">
              <h2>Material solicitado</h2>
<% if (audition.materials().isEmpty()) { %>
              <p>La productora no ha especificado materiales.</p>
<% } else { %>
              <ul class="detail-list">
<% for (String material : audition.materials()) { %>
                <li><%= Web.html(material) %></li>
<% } %>
              </ul>
<% } %>
            </div>
            <div class="detail-section">
              <h2>Roles disponibles</h2>
<% if (audition.roles().isEmpty()) { %>
              <p>La productora todavía no ha publicado los roles de esta convocatoria.</p>
<% } %>
              <div class="roles-grid">
<% for (Casting.Role role : audition.roles()) {
    List<String> missing = requirementFailures.getOrDefault(role.id(), List.of()); %>
                <article class="card panel">
                  <h3><%= Web.html(role.name()) %></h3>
                  <div class="badge-row">
<% for (String fact : new String[] {role.profile(), role.age(), role.gender()}) {
    if (fact != null && !fact.isBlank()) { %>
                    <span class="badge"><%= Web.html(fact) %></span>
<%  }
} %>
                  </div>
<% if (role.description() != null && !role.description().isBlank()) { %>
                  <p style="margin-top:12px; white-space:pre-line"><%= Web.html(role.description()) %></p>
<% } if (role.requirement() != null && !role.requirement().isBlank()) { %>
                  <p style="margin-top:12px; white-space:pre-line"><strong>Requisitos del rol</strong><br><%= Web.html(role.requirement()) %></p>
<% } if (!ApplicationRequirements.names(role.requiredLanguages()).isEmpty()) { %>
                  <p class="form-note" style="margin-top:12px"><strong>Idiomas obligatorios:</strong> <%= Web.html(String.join(", ", ApplicationRequirements.names(role.requiredLanguages()))) %></p>
<% } if (!ApplicationRequirements.names(role.requiredSkills()).isEmpty()) { %>
                  <p class="form-note"><strong>Habilidades obligatorias:</strong> <%= Web.html(String.join(", ", ApplicationRequirements.names(role.requiredSkills()))) %></p>
<% } if (actor && applied.contains(role.id())) { %>
                  <span class="badge success" style="margin-top:12px">Ya te postulaste a este rol</span>
<% } else if (canApply && missing.isEmpty()) { %>
                  <button class="button" type="button" data-apply-role="<%= Web.html(role.id()) %>" style="margin-top:12px">Postularme a este rol</button>
<% } else if (canApply) { %>
                  <div class="auth-message" data-type="error" role="status" style="margin-top:12px" data-requirements-blocked="<%= Web.html(role.id()) %>">
                    <p>Tu perfil no acredita estos requisitos obligatorios:</p>
                    <ul><% for (String reason : missing) { %><li><%= Web.html(reason) %></li><% } %></ul>
                  </div>
                  <div class="form-actions"><button class="button" type="button" disabled>Postularme a este rol</button><a class="button secondary" href="profile.jsp#actor-data-title">Revisar mi perfil</a></div>
<% } else if (accepting && userId == 0) { %>
                  <a class="button" href="auth.jsp" style="margin-top:12px">Iniciar sesión para postularme</a>
<% } %>
                </article>
<% } %>
              </div>
            </div>
          </section>
          <aside class="card panel sticky-card detail-copy">
            <div class="detail-section"><h2>Lugar</h2><p><%= Web.html(audition.location()) %></p><p><%= Web.html(audition.district()) %></p></div>
            <div class="detail-section"><h2>Fecha límite para postularte</h2><p><%= Web.html(audition.deadline()) %></p></div>
            <div class="detail-section"><h2>Fecha y hora de audición</h2><p><%= Web.html(audition.date()) %> · <%= Web.html(audition.time()) %></p></div>
            <div class="detail-section"><h2>Compensación</h2><p><%= Web.html(audition.compensation()) %></p></div>
<% if (!accepting) { %>
            <p class="auth-message" data-type="info"><%= Web.html(audition.applicationBlockReason()) %></p>
<% } if (userId > 0 && userId == audition.producerId()) { %>
            <a class="button secondary" href="edit-audition.jsp?id=db-<%= audition.id() %>">Editar convocatoria</a>
<% } %>
          </aside>
        </div>
<% } %>
      </main>
      <nav class="mobile-nav" id="mobile-nav"></nav>
    </div>
  </div>
<% if (canApply && hasAvailableRole) { %>
  <dialog class="dialog" id="application-dialog" aria-labelledby="application-heading">
    <form id="application-form" action="procesarPostulacion.jsp" method="POST">
      <%= Web.csrfInput(session) %>
      <input type="hidden" name="auditionId" value="<%= audition.id() %>">
      <header class="dialog-header">
        <div><h2 id="application-heading">Enviar postulación</h2><p><%= Web.html(audition.title()) %></p></div>
        <button class="dialog-close" type="button" data-close-dialog aria-label="Cerrar">×</button>
      </header>
      <div class="dialog-body">
        <label class="field"><span class="field-label">Rol al que te postulas</span>
          <select class="select" name="roleId" required>
<% for (Casting.Role role : audition.roles()) {
    if (!applied.contains(role.id()) && requirementFailures.getOrDefault(role.id(), List.of()).isEmpty()) { %>
            <option value="<%= Web.html(role.id()) %>"><%= Web.html(role.name()) %></option>
<%  }
} %>
          </select>
        </label>
        <p class="form-note">Al enviar se comprobarán nuevamente los requisitos obligatorios de tu perfil y la fecha límite de postulación.</p>
        <fieldset class="fieldset" style="margin-top:18px">
          <legend>Materiales de tu portafolio</legend>
<% if (portfolio.isEmpty()) { %>
          <p class="form-note">Puedes <a href="portfolio.jsp">agregar archivos o enlaces a tu portafolio</a> antes de enviar la postulación.</p>
<% } else { %>
          <div class="check-grid">
<% for (Casting.Material material : portfolio) { %>
            <label class="check-option"><input type="checkbox" name="materialId" value="<%= Web.html(material.id()) %>"><%= Web.html(material.name()) %></label>
<% } %>
          </div>
<% } %>
        </fieldset>
        <label class="field" style="margin-top:18px"><span class="field-label">Nota para la productora (opcional)</span>
          <textarea class="textarea" name="note" maxlength="4000" placeholder="Disponibilidad e información relevante"></textarea>
        </label>
      </div>
      <footer class="dialog-actions">
        <button class="button secondary" type="button" data-close-dialog>Cancelar</button>
        <button class="button" type="submit">Confirmar y enviar</button>
      </footer>
    </form>
  </dialog>
<% } %>
</body>
</html>
