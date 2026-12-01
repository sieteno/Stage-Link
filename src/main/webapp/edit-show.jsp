<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="stagelink.*,java.sql.*,java.util.*,java.time.*" %>
<%
    Shows.Performance show=null; String error=""; int id=0; boolean found=true;
    boolean post="POST".equals(request.getMethod());
    try (Connection conn=Database.open()) {
        String requested=Web.field(request,"id");
        if (!requested.isEmpty()) { id=Integer.parseInt(requested); if (id<1) throw new IllegalArgumentException("No se encontró la función."); }
        if (id>0) {
            show=Shows.find(conn,id);
            if (show==null || show.producerId()!=Web.userId(session)) { found=false; response.setStatus(404); error="No se encontró esta función de tu productora."; }
        }
        if (post && found) {
            id=Shows.save(conn,Web.userId(session),id,Shows.readDraft(request));
            session.setAttribute("showMessage","Función guardada correctamente.");
            session.setAttribute("showMessageType","success");
            response.setStatus(303); response.setHeader("Location","my-shows.jsp"); return;
        }
    } catch (IllegalArgumentException issue) { error=issue.getMessage()==null?"Revisa los datos de la función.":issue.getMessage(); response.setStatus(400); }
    catch (SQLException issue) { application.log("No se pudo guardar la función.",issue); error="No se pudo guardar la función. Los datos siguen en el formulario."; response.setStatus(503); }
    boolean locked=show!=null && show.sold()>0;
    String title=locked?show.title():post?Web.field(request,"title"):show==null?"":show.title();
    String description=post?Web.field(request,"description"):show==null?"":show.description();
    String venue=locked?show.venue():post?Web.field(request,"venue"):show==null?"":show.venue();
    String address=locked?show.address():post?Web.field(request,"address"):show==null?"":show.address();
    String starts=locked?show.startsAt().toString():post?Web.field(request,"startsAt"):show==null?"":show.startsAt().toString();
    String closes=post?Web.field(request,"closesAt"):show==null?"":show.closesAt().toString();
    String status=post?Web.field(request,"status"):show==null?"published":show.status();
    List<Shows.EditorZone> zones=Shows.editorZones(request,show);
%>
<!doctype html><html lang="es"><head><title><%= id==0?"Crear":"Editar" %> función · StageLink</title><%@ include file="WEB-INF/tickets-head.jspf" %><script src="javascript/show-editor.js" defer></script></head>
<body data-page="edit-show" <%= Web.shellAttributes(session) %>><%@ include file="WEB-INF/tickets-start.jspf" %>
<div class="page-heading"><div><h1><%= id==0?"Crear obra y función":"Editar función" %></h1><p>Define la información de la obra y los lugares disponibles para esta fecha.</p></div><a class="button secondary" id="cancel-show" href="my-shows.jsp">Volver a mis obras</a></div>
<% if (!error.isEmpty()) { %><p class="ticket-message" id="show-save-error" data-type="error" role="alert"><%= Web.html(error) %></p><% } %>
<% if (found) { %>
<% if (locked) { %><p class="ticket-demo-note">Esta función ya tiene entradas emitidas. Su nombre, teatro, dirección y fecha se conservan. Puedes ajustar descripción, cierre de ventas, aforo y precios para próximas compras.</p><% } %>
<form class="card panel show-form" id="show-form" action="edit-show.jsp" method="POST">
<%= Web.csrfInput(session) %><% if (id>0) { %><input type="hidden" name="id" value="<%= id %>"><% } %>
<h2>La obra y su función</h2><div class="form-grid">
<label class="field span-2"><span class="field-label">Nombre de la obra</span><input class="input" name="title" maxlength="200" value="<%= Web.html(title) %>" required <%= locked?"readonly":"" %>></label>
<label class="field span-2"><span class="field-label">Descripción</span><textarea class="textarea" name="description" maxlength="12000" required><%= Web.html(description) %></textarea></label>
<label class="field"><span class="field-label">Teatro o recinto</span><input class="input" name="venue" maxlength="180" value="<%= Web.html(venue) %>" required <%= locked?"readonly":"" %>></label>
<label class="field"><span class="field-label">Dirección</span><input class="input" name="address" maxlength="255" value="<%= Web.html(address) %>" required <%= locked?"readonly":"" %>></label>
<label class="field"><span class="field-label">Fecha y hora de la función (Panamá)</span><input class="input" type="datetime-local" name="startsAt" value="<%= Web.html(starts) %>" required <%= locked?"readonly":"" %>></label>
<label class="field"><span class="field-label">Cierre de ventas (Panamá)</span><input class="input" type="datetime-local" name="closesAt" value="<%= Web.html(closes) %>" required></label>
<label class="field"><span class="field-label">Estado</span><select class="select" name="status"><option value="published" <%= "published".equals(status)?"selected":"" %>>Publicada · ventas abiertas</option><option value="draft" <%= "draft".equals(status)?"selected":"" %> <%= locked?"disabled":"" %>>Borrador</option><option value="closed" <%= "closed".equals(status)?"selected":"" %>>Ventas cerradas</option></select></label></div>
<h2>Zonas, aforo y precios</h2><p class="form-note">De una a diez zonas. El aforo es la cantidad total de lugares de cada zona. Los precios son de prueba y no generan cobros reales.</p>
<div class="show-zone-editor" id="show-zones">
<% for (Shows.EditorZone zone : zones) { %>
<section class="zone-editor-row" data-sold="<%= zone.sold() %>"><input type="hidden" name="zoneId" value="<%= Web.html(zone.id()) %>"><div class="form-grid">
<label class="field"><span class="field-label">Nombre de zona</span><input class="input" name="zoneName" maxlength="80" value="<%= Web.html(zone.name()) %>" required <%= zone.sold()>0?"readonly":"" %>></label>
<label class="field"><span class="field-label">Aforo total</span><input class="input" type="number" name="zoneCapacity" min="<%= Math.max(1,zone.sold()) %>" max="10000" step="1" value="<%= Web.html(zone.capacity()) %>" required></label>
<label class="field"><span class="field-label">Precio por entrada (B/.)</span><input class="input" type="number" name="zonePrice" min="0" max="10000" step="0.01" value="<%= Web.html(zone.price()) %>" required></label></div>
<p class="form-note"><%= zone.sold() %> entradas emitidas en esta zona.</p><button class="button secondary small" type="button" data-remove-zone <%= zone.sold()>0?"disabled":"" %>>Quitar zona</button></section>
<% } %></div>
<button class="button secondary" id="add-show-zone" type="button">Agregar zona</button>
<div class="form-actions"><a class="button secondary" id="discard-show" href="my-shows.jsp">Cancelar</a><button class="button" id="save-show" type="submit">Guardar función</button></div>
</form>
<template id="zone-template"><section class="zone-editor-row" data-sold="0"><input type="hidden" name="zoneId" value="0"><div class="form-grid"><label class="field"><span class="field-label">Nombre de zona</span><input class="input" name="zoneName" maxlength="80" required></label><label class="field"><span class="field-label">Aforo total</span><input class="input" type="number" name="zoneCapacity" min="1" max="10000" step="1" value="50" required></label><label class="field"><span class="field-label">Precio por entrada (B/.)</span><input class="input" type="number" name="zonePrice" min="0" max="10000" step="0.01" value="10.00" required></label></div><p class="form-note">0 entradas emitidas en esta zona.</p><button class="button secondary small" type="button" data-remove-zone>Quitar zona</button></section></template>
<% } %><%@ include file="WEB-INF/tickets-end.jspf" %></body></html>
