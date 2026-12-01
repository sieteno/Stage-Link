<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="stagelink.*,java.sql.*,java.util.*" %>
<%
    List<Shows.Performance> shows=new ArrayList<>();
    String error="",search=Web.field(request,"query").toLowerCase(Locale.ROOT);
    try (Connection conn=Database.open()) {
        for (Shows.Performance show : Shows.list(conn,null)) {
            String haystack=(show.title()+" "+show.company()+" "+show.venue()).toLowerCase(Locale.ROOT);
            if (search.isEmpty() || haystack.contains(search)) shows.add(show);
        }
    } catch (SQLException issue) { application.log("No se pudo cargar la cartelera.",issue); error="No se pudo cargar la cartelera. Intenta de nuevo."; response.setStatus(503); }
%>
<!doctype html><html lang="es"><head><title>Cartelera · StageLink</title><%@ include file="WEB-INF/tickets-head.jspf" %></head>
<body data-page="shows" <%= Web.shellAttributes(session) %>>
<%@ include file="WEB-INF/tickets-start.jspf" %>
<section class="ticket-hero">
  <div><span class="ticket-eyebrow">OBRAS Y FUNCIONES</span><h1>Tu próxima noche en escena.</h1>
  <p>Elige una función y compra tus entradas como invitado, sin crear una cuenta.</p></div>
  <a class="button secondary" href="my-tickets.jsp">Mis entradas</a>
</section>
<p class="ticket-demo-note">Pago de prueba: esta es una demostración académica y no se realizan cobros reales.</p>
<% if (Web.producer(session)) { %><p><a class="text-button" href="my-shows.jsp">Gestionar mis obras y funciones →</a></p><% } %>
<form class="ticket-search" action="shows.jsp" method="GET" role="search">
<label class="field"><span class="field-label">Buscar una obra, teatro o productora</span><input class="input" name="query" value="<%= Web.html(Web.field(request,"query")) %>" type="search"></label>
<button class="button" type="submit">Buscar</button><a class="text-button" href="shows.jsp">Limpiar</a></form>
<% if (!error.isEmpty()) { %><p class="auth-message ticket-message" data-type="error" role="alert"><%= Web.html(error) %></p><% } %>
<div class="page-heading"><h2>En cartelera</h2><p><%= shows.size() %> funciones</p></div>
<section class="shows-grid">
<% for (Shows.Performance show : shows) { %>
<article class="card show-card" data-show-id="<%= show.id() %>">
  <div class="show-card-cover" aria-hidden="true"><span>STAGE<br>LINK</span><svg viewBox="0 0 100 100" fill="none" stroke="currentColor" stroke-width="2"><path d="M15 18h70v22a10 10 0 0 0 0 20v22H15V60a10 10 0 0 0 0-20V18Z"/><path d="M38 18v64" stroke-dasharray="4 5"/></svg></div>
  <div class="show-card-body"><span class="badge"><%= show.available()==0?"Agotada":"Entradas disponibles" %></span>
  <h3><%= Web.html(show.title()) %></h3><p><%= Web.html(show.company()) %></p>
  <p><strong><%= Web.html(Shows.date(show.startsAt())) %></strong></p><p><%= Web.html(show.venue()) %></p>
  <div class="show-card-price"><span>Desde <strong><%= Shows.money(show.fromPrice()) %></strong></span><small><%= show.available() %> lugares disponibles</small></div>
  <a class="button" href="show.jsp?id=<%= show.id() %>">Ver función</a></div>
</article>
<% } if (shows.isEmpty() && error.isEmpty()) { %><div class="empty-state card panel"><h3>Aún no hay funciones disponibles</h3><p>Las obras aparecerán aquí cuando sus productoras abran la venta de entradas.</p></div><% } %>
</section>
<%@ include file="WEB-INF/tickets-end.jspf" %></body></html>
