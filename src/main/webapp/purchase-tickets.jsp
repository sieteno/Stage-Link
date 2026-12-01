<%@ page contentType="application/json; charset=UTF-8" pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ page import="stagelink.*,java.sql.*,java.util.*" %>
<%
    if (!"POST".equals(request.getMethod())) { response.sendError(405); return; }
    boolean json=request.getHeader("Accept")!=null && request.getHeader("Accept").contains("application/json");
    String intentId=Web.field(request,"intent"),message="";
    int status=400;
    try (Connection conn=Database.open()) {
        TicketSession.Intent intent=TicketSession.intent(session,intentId);
        Ticketing.Purchase purchase=Ticketing.purchase(conn,TicketSession.viewer(session),intent,
                Web.field(request,"buyerName"),Web.field(request,"buyerEmail"),Web.field(request,"paymentScenario"));
        Ticketing.Receipt receipt=purchase.receipt();
        TicketSession.grant(session,receipt.id());
        session.setAttribute("ticketBuyerName",receipt.buyerName());
        session.setAttribute("ticketBuyerEmail",receipt.buyerEmail());
        if (purchase.created()) {
            try { Notifications.add(conn,receipt.producerId(),"Compra de prueba confirmada: "+receipt.quantity()+" entradas para "+receipt.title()+".","show-sales.jsp?id="+receipt.showId()); }
            catch (SQLException notificationIssue) { application.log("La compra se confirmó, pero no se pudo crear su notificación.",notificationIssue); }
        }
        String next="ticket-receipt.jsp?code="+receipt.code();
        if (json) {
            response.setStatus(purchase.created()?201:200);
            out.print(Casting.JSON.toJson(Map.of("ok",true,"code",receipt.code(),"redirect",next)));
        } else { response.setStatus(303); response.setHeader("Location",next); }
        return;
    } catch (Ticketing.CheckoutError issue) { status=issue.status(); message=issue.getMessage(); }
    catch (IllegalArgumentException issue) { status=400; message=issue.getMessage()==null?"Revisa los datos de la compra.":issue.getMessage(); }
    catch (SQLException issue) {
        application.log("No se pudo confirmar la compra de entradas.",issue);
        status=503; message="No se pudo confirmar la compra. Revisa Mis entradas antes de volver a intentarlo; el formulario conserva tu selección.";
    }
    String buyerName=Web.field(request,"buyerName"),buyerEmail=Web.field(request,"buyerEmail");
    if (buyerName.length()<=100) session.setAttribute("ticketBuyerName",buyerName);
    if (buyerEmail.length()<=254) session.setAttribute("ticketBuyerEmail",buyerEmail);
    if (json) { response.setStatus(status); out.print(Casting.JSON.toJson(Map.of("ok",false,"message",message))); }
    else {
        session.setAttribute("ticketCheckoutMessage",message);
        response.setStatus(303);
        response.setHeader("Location","checkout.jsp?intent="+java.net.URLEncoder.encode(intentId,java.nio.charset.StandardCharsets.UTF_8));
    }
%>
