<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="stagelink.*,java.sql.*,java.util.*" %>
<%
    Ticketing.OrderPage orders=new Ticketing.OrderPage(List.of(),0,1,20);
    String error="",recoveryError="";
    try (Connection conn=Database.open()) {
        if ("POST".equals(request.getMethod())) {
            String code=Web.field(request,"code").toUpperCase(Locale.ROOT);
            try {
                Long id=Ticketing.recover(conn,code,Web.field(request,"email"));
                if (id==null) { recoveryError="El código y el correo no coinciden con una compra confirmada."; response.setStatus(400); }
                else { TicketSession.grant(session,id); response.setStatus(303); response.setHeader("Location","ticket-receipt.jsp?code="+code); return; }
            } catch (IllegalArgumentException issue) { recoveryError=issue.getMessage(); response.setStatus(400); }
        }
        int pageNumber=1;
        try { if (!Web.field(request,"page").isEmpty()) pageNumber=Integer.parseInt(Web.field(request,"page")); } catch (NumberFormatException ignored) {}
        orders=Ticketing.myOrders(conn,TicketSession.viewer(session),pageNumber);
    } catch (IllegalArgumentException issue) { recoveryError=issue.getMessage(); response.setStatus(400); }
    catch (SQLException issue) { application.log("No se pudieron consultar las entradas.",issue); error="No se pudieron recuperar tus entradas. Intenta de nuevo."; response.setStatus(503); }
%>
<!doctype html><html lang="es"><head><title>Mis entradas · StageLink</title><%@ include file="WEB-INF/tickets-head.jspf" %></head>
<body data-page="my-tickets" <%= Web.shellAttributes(session) %>><%@ include file="WEB-INF/tickets-start.jspf" %>
<div class="page-heading"><div><h1>Mis entradas</h1><p>Compras de esta visita y comprobantes que hayas recuperado.</p></div><a class="button secondary" href="shows.jsp">Ver cartelera</a></div>
<% if (!error.isEmpty()) { %><p class="ticket-message" data-type="error" role="alert"><%= Web.html(error) %></p><% } %>
<section class="ticket-orders" aria-label="Compras confirmadas">
<% for (Ticketing.Receipt receipt : orders.orders()) { %>
<article class="card panel ticket-order-card" data-purchase-code="<%= receipt.code() %>"><div><span class="badge">Pago de prueba confirmado</span><h2><%= Web.html(receipt.title()) %></h2><p><%= Web.html(Shows.date(receipt.startsAt())) %></p><p><%= receipt.quantity() %> entradas · <%= Shows.money(receipt.totalCents()) %></p><code><%= receipt.code() %></code></div><a class="button secondary" href="ticket-receipt.jsp?code=<%= receipt.code() %>">Ver entradas</a></article>
<% } if (orders.orders().isEmpty() && error.isEmpty()) { %><div class="empty-state card panel"><h2>Todavía no tienes entradas en esta visita</h2><p>Elige una función en la cartelera o recupera una compra anterior.</p></div><% } %>
</section>
<% if (orders.pages()>1) { %><nav class="ticket-pagination" aria-label="Páginas de compras"><% if (orders.page()>1) { %><a class="button secondary" href="my-tickets.jsp?page=<%= orders.page()-1 %>">Anterior</a><% } %><span>Página <%= orders.page() %> de <%= orders.pages() %></span><% if (orders.page()<orders.pages()) { %><a class="button secondary" href="my-tickets.jsp?page=<%= orders.page()+1 %>">Siguiente</a><% } %></nav><% } %>
<section class="card panel ticket-recover"><h2>Recuperar una compra</h2><p>Usa el código que aparece en tu comprobante y el correo indicado al comprar.</p>
<% if (!recoveryError.isEmpty()) { %><p class="ticket-message" data-type="error" role="alert"><%= Web.html(recoveryError) %></p><% } %>
<form id="recover-tickets-form" action="my-tickets.jsp" method="POST"><%= Web.csrfInput(session) %>
<div class="form-grid"><label class="field"><span class="field-label">Código de compra</span><input class="input" name="code" maxlength="32" placeholder="SL-…" required value="<%= Web.html(Web.field(request,"code")) %>"></label><label class="field"><span class="field-label">Correo de la compra</span><input class="input" name="email" type="email" autocomplete="email" maxlength="254" required value="<%= Web.html(Web.field(request,"email")) %>"></label></div><button class="button" type="submit">Recuperar entradas</button></form>
</section><%@ include file="WEB-INF/tickets-end.jspf" %></body></html>
