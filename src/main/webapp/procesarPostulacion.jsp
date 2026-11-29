<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ page import="stagelink.Casting,stagelink.Database,stagelink.Web,java.sql.*" %>
<%
    if (!"POST".equals(request.getMethod())) {
        response.sendError(405);
        return;
    }
    if (Web.producer(session)) {
        response.sendError(403);
        return;
    }
    int auditionId;
    try {
        auditionId = Integer.parseInt(Web.field(request, "auditionId"));
        if (auditionId < 1) throw new IllegalArgumentException();
    } catch (IllegalArgumentException error) {
        response.sendError(400);
        return;
    }
    try (Connection conn = Database.open()) {
        Casting.apply(conn, auditionId, Web.userId(session), Web.field(request, "roleId"),
                Web.field(request, "note"), request.getParameterValues("materialId"));
        session.setAttribute("applicationMessage", "Postulación enviada. Puedes seguir su estado en Postulaciones.");
        session.setAttribute("applicationMessageType", "success");
    } catch (SQLIntegrityConstraintViolationException error) {
        session.setAttribute("applicationMessage", "Ya te postulaste a este rol.");
        session.setAttribute("applicationMessageType", "info");
    } catch (IllegalArgumentException error) {
        session.setAttribute("applicationMessage", error.getMessage());
        session.setAttribute("applicationMessageType", "error");
    } catch (SQLException error) {
        application.log("No se pudo guardar la postulación.", error);
        session.setAttribute("applicationMessage", "No se pudo enviar la postulación. Intenta de nuevo.");
        session.setAttribute("applicationMessageType", "error");
    }
    response.setStatus(303);
    response.setHeader("Location", "audition.jsp?id=" + auditionId);
%>
