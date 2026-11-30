package stagelink;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Base64;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/avatar")
public class AvatarServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        int viewerId = Web.userId(request.getSession());
        int userId;
        try { userId = request.getParameter("user") == null ? viewerId : Integer.parseInt(Web.field(request,"user")); }
        catch (IllegalArgumentException error) { response.sendError(404); return; }
        try (Connection conn = Database.open(); PreparedStatement query = conn.prepareStatement(
                "SELECT rol,perfil_actor_json,perfil_productora_json FROM usuario WHERE id = ?")) {
            if (userId != viewerId) {
                try (PreparedStatement allowed = conn.prepareStatement(
                        "SELECT 1 FROM postulacion p JOIN audicion a ON a.id = p.audicion_id "
                        + "WHERE p.actor_id = ? AND a.productora_id = ? LIMIT 1")) {
                    allowed.setInt(1,userId);
                    allowed.setInt(2,viewerId);
                    try (ResultSet row = allowed.executeQuery()) { if (!row.next()) { response.sendError(404); return; } }
                }
            }
            query.setInt(1, userId);
            try (ResultSet row = query.executeQuery()) {
                String avatar = row.next() ? ("producer".equals(row.getString("rol"))
                        ? Accounts.ProducerProfile.read(row.getString("perfil_productora_json")).avatar()
                        : ActorProfile.read(row.getString("perfil_actor_json")).avatar()) : "";
                if (avatar == null || avatar.isEmpty()) { response.setStatus(204); return; }
                byte[] bytes = Base64.getDecoder().decode(avatar.substring(avatar.indexOf(',') + 1));
                response.setContentType(avatar.substring(5,avatar.indexOf(';')));
                response.setHeader("X-Content-Type-Options", "nosniff");
                response.setContentLength(bytes.length);
                response.getOutputStream().write(bytes);
            }
        } catch (SQLException | IllegalArgumentException error) {
            log("No se pudo recuperar la foto del perfil.", error);
            response.sendError(503);
        }
    }
}
