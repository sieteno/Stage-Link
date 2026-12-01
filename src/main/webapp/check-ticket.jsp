<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="stagelink.*,java.sql.*,java.util.*" %>
<%
    List<Shows.Performance> shows=List.of(); Ticketing.Admission admitted=null; String error="";
    int selected=0;
    try (Connection conn=Database.open()) {
        shows=Shows.list(conn,Web.userId(session));
        if (!Web.field(request,"showId").isEmpty()) selected=Integer.parseInt(Web.field(request,"showId"));
        if ("POST".equals(request.getMethod())) admitted=Ticketing.admit(conn,Web.userId(session),selected,Web.field(request,"code").toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException issue) { error=issue.getMessage()==null?"Revisa el código de entrada.":issue.getMessage(); response.setStatus(issue instanceof Ticketing.CheckoutError?((Ticketing.CheckoutError)issue).status():400); }
    catch (SQLException issue) { application.log("No se pudo registrar el acceso.",issue); error="No se pudo registrar el acceso. Intenta de nuevo."; response.setStatus(503); }
%>
<!doctype html><html lang="es"><head><title>Control de acceso · StageLink</title><%@ include file="WEB-INF/tickets-head.jspf" %></head>
<body data-page="check-ticket" <%= Web.shellAttributes(session) %>><%@ include file="WEB-INF/tickets-start.jspf" %>
<div class="page-heading"><div><h1>Control de acceso</h1><p>Valida las entradas de las obras de tu productora.</p></div><a class="button secondary" href="my-shows.jsp">Mis obras</a></div>
<p class="ticket-demo-note">Control de acceso de prueba. Cada código permite un solo ingreso; validar una entrada la marca como utilizada.</p>
<section class="card panel"><h2>Validar y registrar una entrada</h2><form id="ticket-check-form" action="check-ticket.jsp" method="POST"><%= Web.csrfInput(session) %>
<div class="form-grid"><label class="field"><span class="field-label">Función</span><select class="select" name="showId"><option value="0">Todas mis funciones</option><% for (Shows.Performance show : shows) { %><option value="<%= show.id() %>" <%= selected==show.id()?"selected":"" %>><%= Web.html(show.title()) %> · <%= Web.html(Shows.date(show.startsAt())) %></option><% } %></select></label>
<label class="field"><span class="field-label">Código de entrada</span><input class="input" name="code" id="admission-code" maxlength="32" placeholder="ENT-…" value="<%= Web.html(Web.field(request,"code")) %>" required autocomplete="off" spellcheck="false"><span class="field-hint">Usa el código impreso o el texto que devuelve un lector del QR.</span></label></div>
<button class="button" type="submit">Validar y registrar acceso</button></form>
<% if (!error.isEmpty()) { %><p class="ticket-message" id="admission-error" data-type="error" role="alert"><%= Web.html(error) %></p><% } %>
<% if (admitted!=null) { %><section class="ticket-message ticket-check-result" id="admission-success" data-type="success" role="status"><h2>Entrada válida. Acceso registrado.</h2><p><strong><%= Web.html(admitted.title()) %></strong></p><p><%= Web.html(admitted.buyerName()) %> · Zona <%= Web.html(admitted.zoneName()) %> · Entrada n.º <%= admitted.number() %></p><code><%= admitted.ticketCode() %></code><p><%= Web.html(Shows.date(admitted.usedAt())) %> · Panamá</p></section><% } %>
</section><%@ include file="WEB-INF/tickets-end.jspf" %>
<script>const codeField=document.getElementById("admission-code");if(codeField){codeField.focus();codeField.select();}</script>
</body></html>
