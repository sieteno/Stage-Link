<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="stagelink.*,java.sql.*,java.util.*" %>
<%
    String code=Web.field(request,"code").toUpperCase(Locale.ROOT),error="";
    Ticketing.Receipt receipt=null;
    try (Connection conn=Database.open()) {
        receipt=Ticketing.find(conn,TicketSession.viewer(session),code);
        if (receipt==null) { error="Este comprobante no está disponible en tu visita. Puedes recuperarlo con el código de compra y el correo."; response.setStatus(404); }
    } catch (SQLException issue) { application.log("No se pudo cargar el comprobante.",issue); error="No se pudo recuperar el comprobante. Intenta de nuevo."; response.setStatus(503); }
%>
<!doctype html><html lang="es"><head><title>Comprobante de entradas · StageLink</title><%@ include file="WEB-INF/tickets-head.jspf" %></head>
<body data-page="receipt" <%= Web.shellAttributes(session) %>><%@ include file="WEB-INF/tickets-start.jspf" %>
<% if (receipt==null) { %><section class="empty-state card panel"><h1>No se pudo abrir el comprobante</h1><p><%= Web.html(error) %></p><a class="button" href="my-tickets.jsp?code=<%= Web.html(code) %>">Recuperar mis entradas</a></section>
<% } else { %>
<div class="page-heading"><div><span class="badge">Compra de prueba confirmada</span><h1>Tus entradas están listas.</h1><p><%= Web.html(receipt.title()) %></p></div><a class="button" id="download-tickets" href="ticket-download?code=<%= receipt.code() %>">Descargar entradas en PDF</a></div>
<p class="ticket-demo-note">Entradas de prueba para la demostración académica. No se realizó ningún cobro real.</p>
<section class="card panel"><h2>Comprobante de compra</h2><dl class="ticket-facts receipt-facts">
<div><dt>Código de compra</dt><dd><code id="purchase-code"><%= receipt.code() %></code></dd></div>
<div><dt>Persona compradora</dt><dd><%= Web.html(receipt.buyerName()) %></dd></div><div><dt>Correo para recuperar la compra</dt><dd><%= Web.html(receipt.buyerEmail()) %></dd></div>
<div><dt>Entradas emitidas</dt><dd><%= receipt.quantity() %></dd></div><div><dt>Total del pago de prueba</dt><dd><%= Shows.money(receipt.totalCents()) %></dd></div><div><dt>Referencia de prueba</dt><dd><code><%= receipt.paymentReference() %></code></dd></div></dl>
<p class="form-note">Guarda el PDF, tu código de compra y el correo. Con ellos podrás volver a consultar las entradas.</p></section>
<section class="issued-tickets" aria-label="Entradas emitidas">
<% for (Ticketing.Entry entry : receipt.entries()) { %>
<article class="issued-ticket card" data-entry-code="<%= entry.code() %>">
<div class="issued-ticket-main"><span class="ticket-eyebrow">STAGELINK · ENTRADA DE PRUEBA</span><h2><%= Web.html(receipt.title()) %></h2><p><strong><%= Web.html(Shows.date(receipt.startsAt())) %> · Panamá</strong></p><p><%= Web.html(receipt.venue()) %><br><%= Web.html(receipt.address()) %></p><p>Zona <strong><%= Web.html(entry.zoneName()) %></strong> · Entrada <strong>n.º <%= entry.number() %></strong></p><p>Acceso general dentro de la zona · <%= Shows.money(entry.priceCents()) %></p><p>A nombre de <%= Web.html(receipt.buyerName()) %></p>
<code><%= entry.code() %></code></div><div class="issued-ticket-code"><img src="ticket-qr?purchase=<%= receipt.code() %>&amp;entry=<%= entry.code() %>" width="140" height="140" alt="Código QR de la entrada <%= entry.number() %>"><span class="badge"><%= "used".equals(entry.state())?"Ya utilizada":"Disponible para acceso" %></span><% if (entry.usedAt()!=null) { %><small><%= Web.html(Shows.date(entry.usedAt())) %></small><% } %></div>
</article><% } %>
</section><div class="form-actions"><a class="button secondary" href="my-tickets.jsp">Mis entradas</a><a class="button secondary" href="shows.jsp">Volver a cartelera</a></div>
<% } %><%@ include file="WEB-INF/tickets-end.jspf" %></body></html>
