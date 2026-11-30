<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="stagelink.Database,stagelink.Web,stagelink.Notifications,java.sql.*,java.util.*" %>
<%
    List<Notifications.Item> notifications = List.of();
    String notificationError = "";
    try (Connection conn = Database.open()) {
        if ("POST".equals(request.getMethod())) {
            Integer id = "read".equals(request.getParameter("action")) ? Integer.valueOf(Web.field(request, "id")) : null;
            if (!Set.of("read", "read-all").contains(Web.field(request, "action"))) throw new IllegalArgumentException();
            Notifications.markRead(conn, Web.userId(session), id);
            response.setStatus(303);
            response.setHeader("Location", "notifications.jsp");
            return;
        }
        notifications = Notifications.list(conn, Web.userId(session));
    } catch (IllegalArgumentException error) {
        response.setStatus(400);
        notificationError = "La acción no es válida. Vuelve a abrir las notificaciones.";
    } catch (SQLException error) {
        application.log("No se pudieron consultar o actualizar las notificaciones.", error);
        response.setStatus(503);
        notificationError = "No se pudieron cargar o actualizar las notificaciones. Intenta de nuevo.";
    }
    boolean unread = notifications.stream().anyMatch(item -> !item.read());
%>
<!doctype html>
<html lang="es">
<head>
  <meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Notificaciones · StageLink</title>
  <link rel="stylesheet" href="css/styles.css"><script src="javascript/app.js" defer></script>
</head>
<body data-page="notifications" <%= Web.shellAttributes(session) %>>
<a class="skip-link" href="#main-content">Saltar al contenido</a>
<div class="app-frame"><aside class="sidebar" id="sidebar"></aside><div class="main-column">
<header class="topbar" id="topbar"></header>
<main class="content" id="main-content">
  <div class="page-heading"><div><h1>Notificaciones</h1><p>Confirmaciones y cambios de estado de tus postulaciones.</p></div>
    <form action="notifications.jsp" method="POST">
      <%= Web.csrfInput(session) %><input type="hidden" name="action" value="read-all">
      <button class="button secondary" id="mark-all-read" type="submit" <%= unread ? "" : "disabled" %>>Marcar todas como leídas</button>
    </form>
  </div>
  <% if (!notificationError.isEmpty()) { %><p class="auth-message" data-type="error" role="alert"><%= Web.html(notificationError) %></p><% } %>
  <section class="notification-list" id="notification-list" aria-label="Lista de notificaciones">
  <% for (Notifications.Item item : notifications) { %>
    <article class="card panel notification-card" data-notification-id="<%= item.id() %>" data-read="<%= item.read() %>">
      <span class="badge"><%= item.read() ? "Leída" : "Nueva" %></span>
      <p><%= Web.html(item.message()) %></p><small><%= Web.html(item.date()) %></small>
      <div class="form-actions">
        <a class="button secondary small" href="<%= Web.html(item.link()) %>">Ver detalle</a>
        <% if (!item.read()) { %>
        <form action="notifications.jsp" method="POST">
          <%= Web.csrfInput(session) %><input type="hidden" name="action" value="read">
          <input type="hidden" name="id" value="<%= item.id() %>"><button class="text-button" type="submit">Marcar como leída</button>
        </form><% } %>
      </div>
    </article>
  <% } if (notifications.isEmpty() && notificationError.isEmpty()) { %>
    <div class="empty-state card panel"><p>Aún no tienes notificaciones.</p></div>
  <% } %>
  </section>
</main><nav class="mobile-nav" id="mobile-nav"></nav></div></div>
</body></html>
