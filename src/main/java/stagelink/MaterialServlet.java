package stagelink;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/material")
public class MaterialServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try (Connection conn = Database.open()) {
            Portfolio.FileData file = Portfolio.file(conn, Web.userId(request.getSession()), Integer.parseInt(Web.field(request,"id")));
            if (file == null || file.data() == null) { response.sendError(404); return; }
            response.setContentType(file.mime());
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setHeader("Content-Security-Policy", "sandbox");
            boolean inline = file.mime().startsWith("image/") || file.mime().startsWith("video/") || file.mime().startsWith("audio/") || file.mime().equals("application/pdf");
            response.setHeader("Content-Disposition", (inline && !"1".equals(request.getParameter("download")) ? "inline" : "attachment")
                    + "; filename=\"material\"; filename*=UTF-8''" + URLEncoder.encode(file.filename(), StandardCharsets.UTF_8).replace("+","%20"));
            response.setContentLength(file.data().length);
            response.getOutputStream().write(file.data());
        } catch (IllegalArgumentException error) {
            response.sendError(404);
        } catch (SQLException error) {
            log("No se pudo cargar el archivo del portafolio.", error);
            response.sendError(503, "No se pudo cargar el archivo.");
        }
    }
}
