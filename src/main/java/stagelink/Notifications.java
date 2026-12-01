package stagelink;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class Notifications {
    public record Item(int id, String message, String date, boolean read, String link) {}
    private Notifications() {}

    public static void add(Connection conn, int userId, String message, String link) throws SQLException {
        try (PreparedStatement query = conn.prepareStatement(
                "INSERT INTO notificacion (usuario_id, mensaje, enlace) VALUES (?, ?, ?)")) {
            query.setInt(1, userId);
            query.setString(2, message);
            query.setString(3, link);
            query.executeUpdate();
        }
    }

    public static List<Item> list(Connection conn, int userId) throws SQLException {
        List<Item> items = new ArrayList<>();
        try (PreparedStatement query = conn.prepareStatement(
                "SELECT id, mensaje, fecha, leida, enlace FROM notificacion WHERE usuario_id = ? ORDER BY id DESC LIMIT 100")) {
            query.setInt(1, userId);
            try (ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    String link = row.getString("enlace");
                    if (link == null || !link.matches("(dashboard|audition|subscription|show-sales)\\.jsp(\\?[A-Za-z0-9=&_-]+)?")) link = "dashboard.jsp";
                    items.add(new Item(row.getInt("id"), row.getString("mensaje"), row.getString("fecha"), row.getBoolean("leida"), link));
                }
            }
        }
        return items;
    }

    public static void markRead(Connection conn, int userId, Integer id) throws SQLException {
        try (PreparedStatement query = conn.prepareStatement(
                "UPDATE notificacion SET leida = TRUE WHERE usuario_id = ?" + (id == null ? "" : " AND id = ?"))) {
            query.setInt(1, userId);
            if (id != null) query.setInt(2, id);
            query.executeUpdate();
        }
    }
}
