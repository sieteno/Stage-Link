<%@ page contentType="application/json; charset=UTF-8" pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ page import="stagelink.Casting,stagelink.Database,stagelink.Web,java.sql.*,java.util.*" %>
<%
    if (Web.producer(session)) { response.sendError(403); return; }
    try (Connection conn = Database.open()) {
        out.print(Casting.JSON.toJson(Map.of("applications",Casting.applications(conn,Web.userId(session)),
                "statuses",Casting.APPLICATION_STATUS)));
    } catch (SQLException error) {
        application.log("No se pudieron actualizar las postulaciones del artista.",error);
        response.setStatus(503);
        out.print(Casting.JSON.toJson(Map.of("error","No se pudieron actualizar tus postulaciones.")));
    }
%>
