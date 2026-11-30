<%@ page language="java" contentType="application/json; charset=UTF-8" pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ page import="java.sql.Connection,java.sql.SQLException,stagelink.Database,stagelink.Casting,stagelink.Web" %>
<%
    try (Connection conn = Database.open()) {
        java.util.Map<String,Object> state = new java.util.LinkedHashMap<>(Casting.producerState(conn, Web.userId(session)));
        state.put("subscription",stagelink.Accounts.subscription(conn,Web.userId(session)));
        out.print(Casting.JSON.toJson(state));
    } catch (SQLException error) {
        application.log("No se pudieron actualizar las postulaciones de StageLink.", error);
        response.setStatus(503);
        out.print("{\"error\":true,\"message\":\"No se pudieron actualizar las postulaciones. Intenta de nuevo.\"}");
    }
%>
