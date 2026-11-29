<%@ page contentType="application/json; charset=UTF-8" pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ page import="stagelink.Casting,stagelink.Database,stagelink.Web,java.sql.*,java.util.Map" %>
<%
    if (!"POST".equals(request.getMethod())) {
        response.sendError(405);
        return;
    }
    try (Connection conn = Database.open()) {
        int id = Integer.parseInt(Web.field(request, "id"));
        Casting.updateApplication(conn, Web.userId(session), id, request.getParameter("status"),
                request.getParameter("rating"), request.getParameter("note"));
        out.print(Casting.JSON.toJson(Map.of("ok", true)));
    } catch (IllegalArgumentException error) {
        response.setStatus(400);
        out.print(Casting.JSON.toJson(Map.of("error", error.getMessage() == null ? "Revisa los datos de la postulación." : error.getMessage())));
    } catch (SQLException error) {
        application.log("No se pudo actualizar la postulación.", error);
        response.setStatus(503);
        out.print(Casting.JSON.toJson(Map.of("error", "No se pudo guardar la postulación.")));
    }
%>
