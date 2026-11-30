<%@ page language="java" contentType="application/json; charset=UTF-8" pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ page import="java.sql.Connection,java.sql.SQLException,stagelink.Database,stagelink.Casting,stagelink.Web" %>
<%
    try (Connection conn = Database.open()) {
        out.print(Casting.JSON.toJson(Casting.producerState(conn, Web.userId(session))));
    } catch (SQLException error) {
        application.log("No se pudieron actualizar las postulaciones de StageLink.", error);
        response.setStatus(503);
        out.print("{\"error\":true,\"message\":\"No se pudieron actualizar las postulaciones. Intenta de nuevo.\"}");
    }
%>
