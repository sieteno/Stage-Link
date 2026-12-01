<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="stagelink.*,java.sql.*,java.util.*" %>
<%
    Shows.Performance show=null; Ticketing.OrderPage sales=new Ticketing.OrderPage(List.of(),0,1,20);
    String error=""; long revenue=0;
    try (Connection conn=Database.open()) {
        int id=Integer.parseInt(Web.field(request,"id")),pageNumber=1;
        if (!Web.field(request,"page").isEmpty()) pageNumber=Integer.parseInt(Web.field(request,"page"));
        show=Shows.find(conn,id);
        if (show==null || show.producerId()!=Web.userId(session)) { show=null; throw new IllegalArgumentException("No encontramos esa función de tu productora."); }
        sales=Ticketing.sales(conn,Web.userId(session),id,pageNumber);
        revenue=Ticketing.revenue(conn,Web.userId(session),id);
    } catch (IllegalArgumentException issue) { error=issue.getMessage()==null?"Revisa la función seleccionada.":issue.getMessage(); response.setStatus(404); }
    catch (SQLException issue) { application.log("No se pudieron consultar las ventas.",issue); error="No se pudieron consultar las ventas. Intenta de nuevo."; response.setStatus(503); }
%>
<!doctype html><html lang="es"><head><title>Ventas de entradas · StageLink</title><%@ include file="WEB-INF/tickets-head.jspf" %></head>
<body data-page="show-sales" <%= Web.shellAttributes(session) %>><%@ include file="WEB-INF/tickets-start.jspf" %>
<div class="page-heading"><div><h1>Ventas de entradas</h1><p><%= show==null?"Funciones de tu productora":Web.html(show.title()) %></p></div><a class="button secondary" href="my-shows.jsp">Volver a mis obras</a></div>
<% if (!error.isEmpty()) { %><p class="ticket-message" data-type="error" role="alert"><%= Web.html(error) %></p><% } else if (show!=null) { %>
<p class="ticket-demo-note">Compras confirmadas mediante pagos de prueba. Los importes mostrados no son cobros reales.</p>
<div class="stats-grid"><div class="card stat-card"><strong><%= show.capacity() %></strong><span>Aforo total</span></div><div class="card stat-card"><strong><%= show.sold() %></strong><span>Entradas emitidas</span></div><div class="card stat-card"><strong><%= show.available() %></strong><span>Lugares disponibles</span></div><div class="card stat-card"><strong><%= sales.total() %></strong><span>Compras confirmadas</span></div><div class="card stat-card"><strong><%= Shows.money(revenue) %></strong><span>Importe de prueba</span></div></div>
<div class="form-actions"><a class="button secondary" href="show-sales.jsp?id=<%= show.id() %>&amp;page=<%= sales.page() %>">Actualizar ventas</a><a class="button" href="check-ticket.jsp?showId=<%= show.id() %>">Control de acceso</a><a class="text-button" href="edit-show.jsp?id=<%= show.id() %>">Editar aforo y precios</a></div>
<section class="card panel ticket-table-scroll" aria-label="Compras de la función"><table class="ticket-sales-table"><thead><tr><th>Compra</th><th>Persona compradora</th><th>Entradas</th><th>Importe de prueba</th><th>Comprobante</th></tr></thead><tbody>
<% for (Ticketing.Receipt receipt : sales.orders()) { %><tr data-sale-code="<%= receipt.code() %>"><td><code><%= receipt.code() %></code><small><%= Web.html(Shows.date(receipt.boughtAt())) %></small></td><td><%= Web.html(receipt.buyerName()) %><small><%= Web.html(receipt.buyerEmail()) %></small></td><td><%= receipt.quantity() %><small><%= receipt.entries().stream().filter(entry -> "used".equals(entry.state())).count() %> utilizadas</small></td><td><%= Shows.money(receipt.totalCents()) %></td><td><a class="button secondary small" href="ticket-receipt.jsp?code=<%= receipt.code() %>">Ver comprobante</a></td></tr><% } %>
<% if (sales.orders().isEmpty()) { %><tr><td colspan="5">Aún no hay compras confirmadas para esta función.</td></tr><% } %>
</tbody></table></section>
<% if (sales.pages()>1) { %><nav class="ticket-pagination" aria-label="Páginas de ventas"><% if (sales.page()>1) { %><a class="button secondary" href="show-sales.jsp?id=<%= show.id() %>&amp;page=<%= sales.page()-1 %>">Anterior</a><% } %><span>Página <%= sales.page() %> de <%= sales.pages() %></span><% if (sales.page()<sales.pages()) { %><a class="button secondary" href="show-sales.jsp?id=<%= show.id() %>&amp;page=<%= sales.page()+1 %>">Siguiente</a><% } %></nav><% } %>
<% } %><%@ include file="WEB-INF/tickets-end.jspf" %></body></html>
