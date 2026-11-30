<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ page import="stagelink.Catalog,stagelink.Database,stagelink.Web,java.sql.*" %>
<%
    if (!"POST".equals(request.getMethod())) { response.sendError(405); return; }
    try (Connection conn = Database.open()) {
        int id = Integer.parseInt(Web.field(request,"id"));
        if (id < 1 || !java.util.Set.of("save","remove").contains(Web.field(request,"action"))) throw new IllegalArgumentException();
        Catalog.save(conn,Web.userId(session),id,"save".equals(request.getParameter("action")));
        String next = Web.field(request,"returnTo");
        if (!next.matches("feed\\.jsp(\\?[^\\r\\n#]*)?|audition\\.jsp\\?id=[0-9]+")) next = "feed.jsp";
        response.setStatus(303);
        response.setHeader("Location",next);
    } catch (IllegalArgumentException error) { response.sendError(400,"La convocatoria no es válida."); }
    catch (SQLException error) {
        application.log("No se pudo guardar la convocatoria como favorita.",error);
        response.sendError(503,"No se pudo actualizar la lista de guardadas. Intenta de nuevo.");
    }
%>
