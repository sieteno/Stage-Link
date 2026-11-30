package stagelink;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;

@WebServlet("/portfolio-action")
@MultipartConfig(fileSizeThreshold = 65536, maxFileSize = Portfolio.MAX_FILE, maxRequestSize = 11 * 1024 * 1024)
public class PortfolioServlet extends HttpServlet {
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
        String message = "Material guardado correctamente.";
        int status = 200;
        try (Connection conn = Database.open()) {
            int userId = Web.userId(request.getSession());
            if ("delete".equals(Web.field(request, "action"))) {
                Portfolio.remove(conn, userId, Integer.parseInt(Web.field(request, "id")));
                message = "Material eliminado del portafolio.";
            } else {
                Part part = request.getContentType() != null && request.getContentType().startsWith("multipart/")
                        ? request.getPart("file") : null;
                byte[] bytes = null;
                String filename = null;
                if (part != null && part.getSize() > 0) {
                    filename = part.getSubmittedFileName();
                    try (var input = part.getInputStream()) { bytes = input.readNBytes(Portfolio.MAX_FILE + 1); }
                }
                Portfolio.save(conn, userId, Web.field(request,"name"), Web.field(request,"type"),
                        Web.field(request,"tags"), Web.field(request,"externalUrl"), filename, bytes);
            }
        } catch (IllegalArgumentException | IllegalStateException error) {
            status = 400;
            message = error.getMessage() == null ? "Revisa los datos del material." : error.getMessage();
        } catch (SQLException error) {
            log("No se pudo guardar el portafolio.", error);
            status = 503;
            message = "No se pudo guardar el material. Tus datos siguen en el formulario para volver a intentarlo.";
        }
        if (request.getHeader("Accept") != null && request.getHeader("Accept").contains("application/json")) {
            response.setContentType("application/json; charset=UTF-8");
            response.setStatus(status);
            response.getWriter().print(Casting.JSON.toJson(Map.of("ok", status == 200, "message", message)));
        } else {
            request.getSession().setAttribute("portfolioMessage", message);
            request.getSession().setAttribute("portfolioMessageType", status == 200 ? "success" : "error");
            response.setStatus(303);
            response.setHeader("Location", request.getContextPath() + "/portfolio.jsp");
        }
    }
}
