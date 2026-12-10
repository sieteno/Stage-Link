package stagelink;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.servlet.http.HttpServletRequest;

public final class Catalog {
    public record Entry(Casting.Audition audition, String companySize) {
        public String location() {
            return audition.district() != null && !audition.district().isBlank() ? audition.district() : audition.location();
        }
        public boolean visible(boolean onlySaved, Set<Integer> saved) {
            return onlySaved ? saved.contains(audition.id()) : audition.visibleInFeed();
        }
        public boolean matches(HttpServletRequest request, Set<Integer> saved) {
            boolean onlySaved = request.getParameter("saved") != null;
            if (!visible(onlySaved,saved)) return false;
            String query = fold(Web.field(request,"query"));
            String searchable = audition.title() + " " + audition.company() + " " + audition.description()
                    + " " + audition.location() + " " + audition.district() + " " + audition.roles();
            if (!query.isEmpty() && !fold(searchable).contains(query)) return false;
            if (!choice(request,"type",audition.type()) || !choice(request,"compensation",audition.compensationType())
                    || !choice(request,"companySize",companySize)) return false;
            String role = Web.field(request,"role");
            if (!role.isEmpty() && audition.roles().stream().noneMatch(item -> fold(item.name()).equals(fold(role)))) return false;
            String location = Web.field(request,"location");
            return location.isEmpty() || fold(location()).equals(fold(location)) || fold(audition.location()).equals(fold(location));
        }
    }
    private Catalog() {}
    private static String fold(String value) {
        return Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);
    }
    private static boolean choice(HttpServletRequest request, String name, String actual) {
        String selected = Web.field(request,name);
        return selected.isEmpty() || fold(selected).equals(fold(actual));
    }
    public static List<Entry> list(Connection conn, int userId) throws SQLException {
        List<Entry> entries = new ArrayList<>();
        String sql = "SELECT a.*,u.nombre AS compania,u.perfil_productora_json FROM audicion a LEFT JOIN usuario u ON u.id = a.productora_id "
                + "WHERE a.publicada = TRUE OR EXISTS (SELECT 1 FROM favorito f WHERE f.usuario_id = ? AND f.audicion_id = a.id) ORDER BY a.id DESC";
        try (PreparedStatement query = conn.prepareStatement(sql)) {
            query.setInt(1,userId);
            try (ResultSet row = query.executeQuery()) {
                while (row.next()) entries.add(new Entry(Casting.audition(row),
                        Accounts.ProducerProfile.read(row.getString("perfil_productora_json")).companySize()));
            }
        }
        return entries;
    }
    public static Set<Integer> saved(Connection conn, int userId) throws SQLException {
        Set<Integer> saved = new HashSet<>();
        try (PreparedStatement query = conn.prepareStatement("SELECT audicion_id FROM favorito WHERE usuario_id = ?")) {
            query.setInt(1,userId);
            try (ResultSet row = query.executeQuery()) { while (row.next()) saved.add(row.getInt(1)); }
        }
        return saved;
    }
    public static void save(Connection conn, int userId, int auditionId, boolean save) throws SQLException {
        try (PreparedStatement query = conn.prepareStatement(save
                ? "INSERT IGNORE INTO favorito (usuario_id,audicion_id) SELECT ?,id FROM audicion WHERE id = ?"
                : "DELETE FROM favorito WHERE usuario_id = ? AND audicion_id = ?")) {
            query.setInt(1,userId);
            query.setInt(2,auditionId);
            query.executeUpdate();
        }
    }
}
