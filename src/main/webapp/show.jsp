<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="stagelink.*,java.sql.*,java.util.*" %>
<%
    Shows.Performance show=null; String error="";
    try (Connection conn=Database.open()) {
        show=Shows.find(conn,Integer.parseInt(Web.field(request,"id")));
        if (show==null || "draft".equals(show.status()) && (!Web.producer(session) || show.producerId()!=Web.userId(session))) {
            show=null; error="No encontramos esta función."; response.setStatus(404);
        }
    } catch (IllegalArgumentException issue) { error="No encontramos esta función."; response.setStatus(404); }
    catch (SQLException issue) { application.log("No se pudo cargar la función.",issue); error="No se pudo cargar la función. Intenta de nuevo."; response.setStatus(503); }
%>
<!doctype html><html lang="es"><head><title>Función · StageLink</title><%@ include file="WEB-INF/tickets-head.jspf" %><script src="javascript/ticket-order.js" defer></script></head>
<body data-page="show" <%= Web.shellAttributes(session) %>><%@ include file="WEB-INF/tickets-start.jspf" %>
<% if (show==null) { %><div class="empty-state card panel"><h1><%= Web.html(error) %></h1><a class="button" href="shows.jsp">Volver a cartelera</a></div>
<% } else { %>
<div class="page-heading"><div><span class="badge"><%= Shows.statusLabel(show) %></span><h1><%= Web.html(show.title()) %></h1><p><%= Web.html(show.company()) %></p></div><a class="button secondary" href="shows.jsp">Volver a cartelera</a></div>
<div class="ticket-layout">
<section class="card panel"><h2>Sobre la obra</h2><p class="preserve-lines"><%= Web.html(show.description()) %></p>
<dl class="ticket-facts"><div><dt>Fecha y hora</dt><dd><%= Web.html(Shows.date(show.startsAt())) %> · Panamá</dd></div><div><dt>Teatro</dt><dd><%= Web.html(show.venue()) %></dd></div><div><dt>Dirección</dt><dd><%= Web.html(show.address()) %></dd></div><div><dt>Cierre de ventas</dt><dd><%= Web.html(Shows.date(show.closesAt())) %></dd></div></dl>
<p class="form-note">Acceso general dentro de cada zona. Las entradas se numeran al confirmar la compra; no se elige un asiento individual.</p>
</section>
<section class="card panel"><h2>Elige tus entradas</h2><p class="form-note">Hasta diez entradas por compra. Los lugares se confirman al aprobar el pago de prueba.</p>
<form id="ticket-selection-form" action="checkout.jsp" method="POST">
<%= Web.csrfInput(session) %><input type="hidden" name="showId" value="<%= show.id() %>">
<div class="ticket-zone-list">
<% for (Shows.Zone zone : show.zones()) { boolean enabled=show.accepting()&&zone.available()>0; %>
<div class="ticket-zone"><div><strong><%= Web.html(zone.name()) %></strong><p><%= Shows.money(zone.priceCents()) %> por entrada</p><small><%= zone.available() %> de <%= zone.capacity() %> lugares disponibles</small></div>
<label class="field"><span class="field-label">Cantidad</span><input class="input ticket-quantity" type="number" name="qty_<%= zone.id() %>" aria-label="Entradas para <%= Web.html(zone.name()) %>" min="0" max="<%= Math.min(10,zone.available()) %>" step="1" value="0" data-price-cents="<%= zone.priceCents() %>" <%= enabled?"required":"disabled" %>></label></div>
<% } %></div>
<div class="ticket-order-total" aria-live="polite"><span><strong id="ticket-count">0</strong> entradas</span><strong id="ticket-total">B/. 0.00</strong></div>
<p id="ticket-selection-error" class="form-note" role="status">Selecciona entre una y diez entradas.</p>
<button class="button ticket-wide" id="ticket-continue" type="submit" disabled>Continuar con la compra</button>
<% if (!show.accepting() || show.available()==0) { %><p class="ticket-message" data-type="info"><%= show.available()==0?"Esta función está agotada.":"Las ventas de esta función están cerradas." %></p><% } %>
<a class="text-button" href="show.jsp?id=<%= show.id() %>">Actualizar disponibilidad</a>
</form></section></div>
<% } %><%@ include file="WEB-INF/tickets-end.jspf" %></body></html>
