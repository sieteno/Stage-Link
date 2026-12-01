<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ page import="stagelink.*,java.sql.*,java.util.*" %>
<%
    if (!"POST".equals(request.getMethod())) { response.sendError(405); return; }
    String message="",type="success";
    try (Connection conn=Database.open()) {
        String action=Web.field(request,"action");
        if (!Set.of("open","close").contains(action)) throw new IllegalArgumentException("La acción de ventas no es válida.");
        Shows.changeSales(conn,Web.userId(session),Integer.parseInt(Web.field(request,"id")),"open".equals(action));
        message="open".equals(action)?"Ventas abiertas. La función está disponible en la cartelera.":"Ventas cerradas. Las entradas ya emitidas siguen siendo válidas.";
    } catch (IllegalArgumentException issue) { type="error"; message=issue.getMessage()==null?"Revisa la función seleccionada.":issue.getMessage(); }
    catch (SQLException issue) { application.log("No se pudo actualizar la venta de entradas.",issue); type="error"; message="No se pudo guardar el cambio de ventas. Intenta de nuevo."; }
    session.setAttribute("showMessage",message); session.setAttribute("showMessageType",type);
    response.setStatus(303); response.setHeader("Location","my-shows.jsp");
%>
