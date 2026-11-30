<%@ page contentType="application/json; charset=UTF-8" pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ page import="stagelink.Accounts,stagelink.Database,stagelink.Casting,stagelink.Web,java.sql.*,java.util.*" %>
<%
    try (Connection conn = Database.open()) {
        if ("POST".equals(request.getMethod())) {
            Accounts.changeSubscription(conn, Web.userId(session), Web.field(request, "action"), Web.field(request, "planId"));
        }
        out.print(Casting.JSON.toJson(Accounts.state(conn, Web.userId(session))));
    } catch (IllegalArgumentException error) {
        response.setStatus(400);
        out.print(Casting.JSON.toJson(Map.of("error", error.getMessage())));
    } catch (SQLException error) {
        application.log("No se pudo cargar la cuenta de productora.", error);
        response.setStatus(503);
        out.print(Casting.JSON.toJson(Map.of("error", "No se pudieron guardar o recuperar los datos de la cuenta.")));
    }
%>
