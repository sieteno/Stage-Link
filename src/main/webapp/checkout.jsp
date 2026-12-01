<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="stagelink.*,java.sql.*,java.util.*" %>
<%
    TicketSession.Intent intent=null;
    String error="",flash=(String) session.getAttribute("ticketCheckoutMessage");
    session.removeAttribute("ticketCheckoutMessage");
    try {
        if ("POST".equals(request.getMethod())) {
            try (Connection conn=Database.open()) {
                Ticketing.Quote quote=Ticketing.quote(conn,Integer.parseInt(Web.field(request,"showId")),Ticketing.readCart(request));
                intent=TicketSession.issue(session,quote);
            }
        } else intent=TicketSession.intent(session,Web.field(request,"intent"));
    } catch (IllegalArgumentException issue) { error=issue.getMessage()==null?"Revisa la selección de entradas.":issue.getMessage(); response.setStatus(issue instanceof Ticketing.CheckoutError?((Ticketing.CheckoutError)issue).status():400); }
    catch (SQLException issue) { application.log("No se pudo preparar la compra.",issue); error="No se pudo recuperar la disponibilidad. Intenta de nuevo."; response.setStatus(503); }
%>
<!doctype html><html lang="es"><head><title>Confirmar compra · StageLink</title><%@ include file="WEB-INF/tickets-head.jspf" %><script src="javascript/ticket-payment.js" defer></script></head>
<body data-page="checkout" <%= Web.shellAttributes(session) %>><%@ include file="WEB-INF/tickets-start.jspf" %>
<% if (intent==null) { %><section class="empty-state card panel"><h1>No se pudo preparar la compra</h1><p><%= Web.html(error) %></p><a class="button" href="shows.jsp">Volver a elegir entradas</a></section>
<% } else { Ticketing.Quote quote=intent.quote(); Shows.Performance show=quote.show(); %>
<div class="page-heading"><div><span class="badge"><%= Web.guest(session)?"Compra como invitado":"Sin registro adicional" %></span><h1>Confirma tu compra</h1><p><%= Web.html(show.title()) %></p></div><a class="button secondary" href="show.jsp?id=<%= show.id() %>">Modificar selección</a></div>
<p class="ticket-demo-note">Pago de prueba: no se solicitarán datos de tarjeta ni se cobrará dinero real.</p>
<div class="ticket-layout">
<section class="card panel"><h2>Resumen de entradas</h2><p><%= Web.html(Shows.date(show.startsAt())) %> · Panamá</p><p><%= Web.html(show.venue()) %></p>
<div class="ticket-summary-lines"><% for (Ticketing.Line line : quote.lines()) { %>
<div><span><strong><%= Web.html(line.zoneName()) %></strong><br><%= line.quantity() %> × <%= Shows.money(line.priceCents()) %></span><strong><%= Shows.money(line.subtotal()) %></strong></div>
<% } %></div><div class="ticket-order-total"><span><%= quote.quantity() %> entradas · Total de prueba</span><strong id="checkout-total"><%= Shows.money(quote.totalCents()) %></strong></div>
<p class="form-note">Los lugares todavía no están reservados. La compra se confirma al aprobar el pago.</p></section>
<section class="card panel"><h2>Datos para tus entradas</h2>
<form id="ticket-payment-form" action="purchase-tickets.jsp" method="POST">
<%= Web.csrfInput(session) %><input type="hidden" name="intent" value="<%= intent.id() %>">
<div class="auth-message ticket-message" data-type="error" role="alert" id="ticket-payment-error" <%= flash==null?"hidden":"" %>><%= Web.html(flash) %></div>
<label class="field"><span class="field-label">Nombre de la persona compradora</span><input class="input" name="buyerName" maxlength="100" autocomplete="name" required value="<%= Web.html(session.getAttribute("ticketBuyerName")) %>"></label>
<label class="field"><span class="field-label">Correo electrónico</span><input class="input" name="buyerEmail" type="email" maxlength="254" autocomplete="email" required value="<%= Web.html(session.getAttribute("ticketBuyerEmail")) %>"><span class="field-hint">Con este correo y tu código de compra podrás recuperar las entradas.</span></label>
<label class="field"><span class="field-label">Pago de prueba</span><select class="select" name="paymentScenario"><option value="approved">Tarjeta de prueba aprobada</option><option value="declined">Tarjeta de prueba rechazada</option></select></label>
<p class="form-note">Para comprobar el caso fallido, elige la tarjeta rechazada. No se generarán entradas ni se ocuparán lugares.</p>
<button class="button ticket-wide" type="submit" id="ticket-pay">Confirmar pago de prueba · <%= Shows.money(quote.totalCents()) %></button>
<a class="text-button" href="show.jsp?id=<%= show.id() %>">Cancelar compra y volver a la función</a>
</form></section></div>
<% } %><%@ include file="WEB-INF/tickets-end.jspf" %></body></html>
