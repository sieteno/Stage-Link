<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="stagelink.*,java.sql.*,java.util.*" %>
<%
    List<Shows.Performance> shows=List.of();
    String error="",message=(String)session.getAttribute("showMessage"),messageType=(String)session.getAttribute("showMessageType");
    session.removeAttribute("showMessage"); session.removeAttribute("showMessageType");
    try (Connection conn=Database.open()) { shows=Shows.list(conn,Web.userId(session)); }
    catch (SQLException issue) { application.log("No se pudieron leer las obras de la productora.",issue); error="No se pudieron recuperar tus funciones. Intenta de nuevo."; response.setStatus(503); }
%>
<!doctype html><html lang="es"><head><title>Mis obras y funciones · StageLink</title><%@ include file="WEB-INF/tickets-head.jspf" %></head>
<body data-page="manage-shows" <%= Web.shellAttributes(session) %>><%@ include file="WEB-INF/tickets-start.jspf" %>
<div class="page-heading"><div><span class="ticket-eyebrow">TAQUILLA DE LA PRODUCTORA</span><h1>Mis obras y funciones</h1><p>Crea la cartelera y administra precios, aforo y ventas de entradas.</p></div><a class="button" id="create-show" href="edit-show.jsp">Crear obra y función</a></div>
<p class="ticket-demo-note">Las compras usan pagos de prueba. No se realizan cobros reales.</p>
<% if (message!=null) { %><p class="ticket-message" data-type="<%= Web.html(messageType) %>" role="status"><%= Web.html(message) %></p><% } %>
<% if (!error.isEmpty()) { %><p class="ticket-message" data-type="error" role="alert"><%= Web.html(error) %></p><% } %>
<div class="show-manager-list">
<% for (Shows.Performance show : shows) { %>
<article class="card panel" data-managed-show="<%= show.id() %>">
<span class="badge"><%= Shows.statusLabel(show) %></span><h2><%= Web.html(show.title()) %></h2>
<p><%= Web.html(Shows.date(show.startsAt())) %> · <%= Web.html(show.venue()) %></p>
<div class="management-meta"><span class="badge">Aforo: <%= show.capacity() %></span><span class="badge">Emitidas: <%= show.sold() %></span><span class="badge">Disponibles: <%= show.available() %></span></div>
<div class="show-manager-actions">
<a class="button small" href="show-sales.jsp?id=<%= show.id() %>">Ver ventas</a>
<a class="button secondary small" href="edit-show.jsp?id=<%= show.id() %>">Editar función</a>
<a class="button secondary small" href="show.jsp?id=<%= show.id() %>">Ver función</a>
<a class="button secondary small" href="check-ticket.jsp?showId=<%= show.id() %>">Control de acceso</a>
<form action="show-action.jsp" method="POST"><%= Web.csrfInput(session) %><input type="hidden" name="id" value="<%= show.id() %>"><input type="hidden" name="action" value="<%= show.accepting()?"close":"open" %>"><button class="button secondary small" type="submit" <%= !show.accepting() && !show.closesAt().isAfter(Shows.now())?"disabled":"" %>><%= show.accepting()?"Cerrar ventas":"Abrir ventas" %></button></form>
</div><% if (!show.closesAt().isAfter(Shows.now())) { %><p class="form-note">El período de venta terminó. Para abrir ventas, las fechas de la función y del cierre deben estar en el futuro.</p><% } %>
</article>
<% } if (shows.isEmpty() && error.isEmpty()) { %><div class="empty-state card panel"><h2>Tu primera función empieza aquí</h2><p>Crea una obra, indica su fecha y define las zonas con precio y aforo. Al publicarla, aparecerá en la cartelera para invitados.</p><a class="button" href="edit-show.jsp">Crear mi primera función</a></div><% } %>
</div><%@ include file="WEB-INF/tickets-end.jspf" %></body></html>
