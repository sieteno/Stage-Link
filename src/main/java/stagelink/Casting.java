package stagelink;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Casting {
    public static final Gson JSON = new Gson();
    public static final Map<String, String> APPLICATION_STATUS = Map.of(
            "pending", "Pendiente", "shortlisted", "En preselección",
            "accepted", "Aceptada", "rejected", "Rechazada");

    public record Role(String id, String name, String profile, String age, String gender,
                       String description, String requirement, String requiredLanguages, String requiredSkills) {}

    public record Material(String id, String type, String name, String url) {}

    public record Audition(int id, int producerId, String title, String company, String type,
                           String description, String compensationType, String compensation,
                           String requirements, String location, String district, String deadline,
                           String date, String time, boolean published, List<Role> roles,
                           List<String> materials, boolean rolesStored) {
        public boolean accepting() {
            return applicationBlockReason().isEmpty();
        }

        public boolean expired() {
            return deadline != null && !deadline.isBlank() && LocalDate.parse(deadline).isBefore(Web.today());
        }

        public boolean visibleInFeed() {
            return published && (deadline == null || deadline.isBlank()
                    || !LocalDate.parse(deadline).isBefore(Web.today().minusDays(7)));
        }

        public String applicationBlockReason() {
            if (expired()) {
                return "El plazo para postularse a esta convocatoria terminó.";
            }
            return published ? "" : "Esta convocatoria está cerrada y no recibe postulaciones.";
        }
    }

    public record Application(int id, int auditionId, String title, String roleName,
                              String status, String appliedAt) {}

    private Casting() {}

    public static String normalizeRoles(String value) {
        if (value == null) {
            return null;
        }
        List<Role> incoming = parseList(value, Role[].class);
        if (incoming.isEmpty() || incoming.size() > 100) {
            throw new IllegalArgumentException("Agrega entre 1 y 100 roles a la convocatoria.");
        }
        List<Role> normalized = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (Role role : incoming) {
            if (role == null) {
                throw new IllegalArgumentException("Revisa la información de los roles.");
            }
            String id = role.id() == null || role.id().isBlank() ? UUID.randomUUID().toString() : role.id();
            if (!id.matches("[A-Za-z0-9_-]{1,80}") || !ids.add(id)) {
                throw new IllegalArgumentException("Cada rol debe tener un identificador distinto.");
            }
            String name = bounded(role.name(), 160);
            if (name.isEmpty()) {
                throw new IllegalArgumentException("Cada rol necesita un nombre.");
            }
            normalized.add(new Role(id, name, bounded(role.profile(), 500), bounded(role.age(), 100),
                    bounded(role.gender(), 100), bounded(role.description(), 4000), bounded(role.requirement(), 4000),
                    ApplicationRequirements.normalize(role.requiredLanguages()),
                    ApplicationRequirements.normalize(role.requiredSkills())));
        }
        String result = JSON.toJson(normalized);
        if (result.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 60_000) {
            throw new IllegalArgumentException("La información de los roles es demasiado extensa.");
        }
        return result;
    }

    public static String normalizeMaterials(String value) {
        if (value == null) {
            return null;
        }
        List<String> incoming = parseList(value, String[].class);
        if (incoming.size() > 30) {
            throw new IllegalArgumentException("La lista de materiales es demasiado extensa.");
        }
        List<String> names = new ArrayList<>();
        for (String name : incoming) {
            String clean = bounded(name, 160);
            if (clean.isEmpty()) {
                throw new IllegalArgumentException("Revisa la lista de materiales solicitados.");
            }
            names.add(clean);
        }
        return JSON.toJson(names);
    }

    private static String bounded(String value, int max) {
        String text = value == null ? "" : value.trim();
        if (text.length() > max) {
            throw new IllegalArgumentException("La información supera el tamaño permitido.");
        }
        return text;
    }

    private static <T> List<T> parseList(String value, Class<T[]> type) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        try {
            T[] data = JSON.fromJson(value, type);
            if (data == null) {
                throw new IllegalArgumentException("Revisa la información de la convocatoria.");
            }
            return Arrays.asList(data);
        } catch (JsonParseException error) {
            throw new IllegalArgumentException("Revisa la información de la convocatoria.", error);
        }
    }

    static Audition audition(ResultSet row) throws SQLException {
        String roles = row.getString("roles_json");
        return new Audition(row.getInt("id"), row.getInt("productora_id"), row.getString("titulo"),
                row.getString("compania"), row.getString("tipo"), row.getString("descripcion"),
                row.getString("tipo_compensacion"), row.getString("detalle_pago"), row.getString("requisitos"),
                row.getString("lugar"), row.getString("distrito"), row.getString("fecha_limite"),
                row.getString("fecha_audicion"), row.getString("hora"), row.getBoolean("publicada"),
                parseList(roles, Role[].class), parseList(row.getString("materiales_json"), String[].class),
                roles != null);
    }

    public static Audition find(Connection conn, int id) throws SQLException {
        String sql = "SELECT a.*, u.nombre AS compania FROM audicion a "
                + "LEFT JOIN usuario u ON u.id = a.productora_id WHERE a.id = ?";
        try (PreparedStatement query = conn.prepareStatement(sql)) {
            query.setInt(1, id);
            try (ResultSet row = query.executeQuery()) {
                return row.next() ? audition(row) : null;
            }
        }
    }

    public static List<Material> portfolio(Connection conn, int userId) throws SQLException {
        List<Material> materials = new ArrayList<>();
        String sql = "SELECT id, nombre, tipo_material, enlace_externo, nombre_archivo FROM portafolio WHERE usuario_id = ? AND eliminado = FALSE ORDER BY id";
        try (PreparedStatement query = conn.prepareStatement(sql)) {
            query.setInt(1, userId);
            try (ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    String url = row.getString("enlace_externo");
                    if (row.getString("nombre_archivo") != null) url = "material?id=" + row.getInt("id");
                    if (url != null && (Web.httpLink(url) || url.matches("material\\?id=[0-9]+"))) {
                        materials.add(new Material(Integer.toString(row.getInt("id")), row.getString("tipo_material"),
                                row.getString("nombre"), url));
                    }
                }
            }
        }
        return materials;
    }

    public static Set<String> appliedRoles(Connection conn, int auditionId, int userId) throws SQLException {
        Set<String> roles = new HashSet<>();
        try (PreparedStatement query = conn.prepareStatement(
                "SELECT rol_id FROM postulacion WHERE audicion_id = ? AND actor_id = ?")) {
            query.setInt(1, auditionId);
            query.setInt(2, userId);
            try (ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    roles.add(row.getString("rol_id"));
                }
            }
        }
        return roles;
    }

    public static ActorProfile applicantProfile(Connection conn, int userId) throws SQLException {
        return applicantProfile(conn, userId, false);
    }

    private static ActorProfile applicantProfile(Connection conn, int userId, boolean lock) throws SQLException {
        String sql = "SELECT perfil_actor_json FROM usuario WHERE id = ? AND rol = 'actor'"
                + (lock ? " FOR UPDATE" : "");
        try (PreparedStatement query = conn.prepareStatement(sql)) {
            query.setInt(1, userId);
            try (ResultSet row = query.executeQuery()) {
                if (!row.next()) throw new IllegalArgumentException("No se encontró una cuenta de artista para postularse.");
                return ActorProfile.read(row.getString("perfil_actor_json"));
            }
        }
    }

    public static void apply(Connection conn, int auditionId, int userId, String roleId,
                             String note, String[] materialIds) throws SQLException {
        conn.setAutoCommit(false);
        try {
            try (PreparedStatement lock = conn.prepareStatement("SELECT id FROM audicion WHERE id = ? FOR UPDATE")) {
                lock.setInt(1, auditionId);
                try (ResultSet row = lock.executeQuery()) {
                    if (!row.next()) {
                        throw new IllegalArgumentException("La convocatoria ya no está disponible.");
                    }
                }
            }
            Audition audition = find(conn, auditionId);
            if (!audition.accepting()) {
                throw new IllegalArgumentException(audition.applicationBlockReason());
            }
            Role role = audition.roles().stream().filter(item -> item.id().equals(roleId)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("El rol seleccionado ya no está disponible."));
            List<String> missing = ApplicationRequirements.missing(role, applicantProfile(conn, userId, true));
            if (!missing.isEmpty()) {
                throw new IllegalArgumentException("Tu perfil no coincide con los requisitos de este rol. Revisa: "
                        + String.join("; ", missing) + ". Revisa tu perfil antes de volver a intentarlo.");
            }
            String cleanNote = bounded(note, 4000);
            List<Material> selected = new ArrayList<>();
            Map<String, Material> allowed = new LinkedHashMap<>();
            for (Material material : portfolio(conn, userId)) {
                allowed.put(material.id(), material);
            }
            Set<String> requested = materialIds == null ? Set.of() : new HashSet<>(Arrays.asList(materialIds));
            for (String id : requested) {
                Material material = allowed.get(id);
                if (material == null) {
                    throw new IllegalArgumentException("Elige materiales de tu propio portafolio.");
                }
                selected.add(material);
            }
            String sql = "INSERT INTO postulacion (audicion_id, actor_id, rol_id, nombre_rol, nota, materiales_json) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";
            try (PreparedStatement query = conn.prepareStatement(sql)) {
                query.setInt(1, auditionId);
                query.setInt(2, userId);
                query.setString(3, role.id());
                query.setString(4, role.name());
                query.setString(5, cleanNote);
                query.setString(6, JSON.toJson(selected));
                query.executeUpdate();
            }
            if (audition.producerId() > 0) {
                Notifications.add(conn, audition.producerId(), "Nueva postulación para " + role.name() + " en " + audition.title() + ".",
                        "dashboard.jsp?audition=db-" + auditionId);
            }
            Notifications.add(conn, userId, "Tu postulación para " + role.name() + " en " + audition.title() + " fue enviada.",
                    "audition.jsp?id=" + auditionId);
            conn.commit();
        } catch (SQLException | RuntimeException error) {
            conn.rollback();
            throw error;
        } finally {
            conn.setAutoCommit(true);
        }
    }

    public static List<Application> applications(Connection conn, int actorId) throws SQLException {
        List<Application> applications = new ArrayList<>();
        String sql = "SELECT p.id, p.audicion_id, p.nombre_rol, p.estado, p.fecha, a.titulo "
                + "FROM postulacion p JOIN audicion a ON a.id = p.audicion_id WHERE p.actor_id = ? ORDER BY p.id DESC";
        try (PreparedStatement query = conn.prepareStatement(sql)) {
            query.setInt(1, actorId);
            try (ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    applications.add(new Application(row.getInt("id"), row.getInt("audicion_id"), row.getString("titulo"),
                            row.getString("nombre_rol"), row.getString("estado"), row.getString("fecha")));
                }
            }
        }
        return applications;
    }

    public static Map<String, Object> producerState(Connection conn, int producerId) throws SQLException {
        List<Map<String, Object>> auditions = new ArrayList<>();
        String sql = "SELECT a.*, u.nombre AS compania FROM audicion a "
                + "JOIN usuario u ON u.id = a.productora_id WHERE a.productora_id = ? ORDER BY a.id DESC";
        try (PreparedStatement query = conn.prepareStatement(sql)) {
            query.setInt(1, producerId);
            try (ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    Audition item = audition(row);
                    Map<String, Object> values = new LinkedHashMap<>();
                    values.put("id", "db-" + item.id());
                    values.put("title", item.title());
                    values.put("type", item.type());
                    values.put("description", item.description());
                    values.put("compensationType", item.compensationType());
                    values.put("compensation", item.compensation());
                    values.put("requirements", item.requirements());
                    values.put("location", item.location());
                    values.put("district", item.district());
                    values.put("deadline", item.deadline());
                    values.put("date", item.date());
                    values.put("time", item.time());
                    values.put("status", item.published() ? "published" : "closed");
                    values.put("roles", item.roles());
                    values.put("rolesStored", item.rolesStored());
                    values.put("materials", item.materials());
                    auditions.add(values);
                }
            }
        }
        return Map.of("auditions", auditions, "candidates", candidates(conn, producerId));
    }

    private static List<Map<String, Object>> candidates(Connection conn, int producerId) throws SQLException {
        List<Map<String, Object>> candidates = new ArrayList<>();
        String sql = "SELECT p.*, u.nombre, u.ciudad, u.biografia, u.telefono, u.perfil_actor_json FROM postulacion p "
                + "JOIN audicion a ON a.id = p.audicion_id JOIN usuario u ON u.id = p.actor_id "
                + "WHERE a.productora_id = ? ORDER BY p.id DESC";
        try (PreparedStatement query = conn.prepareStatement(sql)) {
            query.setInt(1, producerId);
            try (ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", "application-" + row.getInt("id"));
                    item.put("auditionId", "db-" + row.getInt("audicion_id"));
                    item.put("roleId", row.getString("rol_id"));
                    item.put("roleName", row.getString("nombre_rol"));
                    item.put("name", row.getString("nombre"));
                    item.put("city", row.getString("ciudad"));
                    item.put("bio", row.getString("biografia"));
                    item.put("phone", row.getString("telefono"));
                    ActorProfile profile = ActorProfile.read(row.getString("perfil_actor_json"));
                    item.put("avatarUrl", profile.avatar().isEmpty() ? "" : "avatar?user=" + row.getInt("actor_id"));
                    item.put("age", profile.age());
                    item.put("height", profile.height());
                    item.put("gender", profile.gender());
                    item.put("ageRange", profile.ageRange());
                    item.put("languages", profile.languages());
                    item.put("skills", profile.skillList());
                    item.put("workHistory", profile.workHistory());
                    item.put("appliedAt", row.getString("fecha"));
                    item.put("status", row.getString("estado"));
                    item.put("rating", row.getInt("calificacion"));
                    item.put("note", row.getString("nota_privada"));
                    item.put("applicantNote", row.getString("nota"));
                    item.put("materials", parseList(row.getString("materiales_json"), Material[].class));
                    candidates.add(item);
                }
            }
        }
        return candidates;
    }

    public static void updateApplication(Connection conn, int producerId, int id, String status,
                                         String rating, String note) throws SQLException {
        String sql = "UPDATE postulacion p JOIN audicion a ON a.id = p.audicion_id "
                + "SET p.estado = COALESCE(?, p.estado), p.calificacion = COALESCE(?, p.calificacion), "
                + "p.nota_privada = COALESCE(?, p.nota_privada) WHERE p.id = ? AND a.productora_id = ?";
        if (status != null && !APPLICATION_STATUS.containsKey(status)) {
            throw new IllegalArgumentException("El estado seleccionado no es válido.");
        }
        Integer score = rating == null ? null : Integer.valueOf(rating);
        if (score != null && (score < 0 || score > 5)) {
            throw new IllegalArgumentException("La calificación debe estar entre 0 y 5.");
        }
        conn.setAutoCommit(false);
        try {
            int actorId;
            int auditionId;
            String previousStatus;
            String title;
            String roleName;
            try (PreparedStatement lock = conn.prepareStatement(
                    "SELECT p.actor_id, p.audicion_id, p.estado, p.nombre_rol, a.titulo FROM postulacion p "
                    + "JOIN audicion a ON a.id = p.audicion_id WHERE p.id = ? AND a.productora_id = ? FOR UPDATE")) {
                lock.setInt(1, id);
                lock.setInt(2, producerId);
                try (ResultSet row = lock.executeQuery()) {
                    if (!row.next()) throw new IllegalArgumentException("La postulación no está disponible para tu cuenta.");
                    actorId = row.getInt("actor_id");
                    auditionId = row.getInt("audicion_id");
                    previousStatus = row.getString("estado");
                    title = row.getString("titulo");
                    roleName = row.getString("nombre_rol");
                }
            }
            try (PreparedStatement query = conn.prepareStatement(sql)) {
                query.setString(1, status);
                query.setObject(2, score, java.sql.Types.INTEGER);
                query.setString(3, note == null ? null : bounded(note, 500));
                query.setInt(4, id);
                query.setInt(5, producerId);
                query.executeUpdate();
            }
            if (status != null && !status.equals(previousStatus)) {
                Notifications.add(conn, actorId, "Tu postulación para " + roleName + " en " + title + ": "
                        + APPLICATION_STATUS.get(status) + ".", "audition.jsp?id=" + auditionId);
            }
            conn.commit();
        } catch (SQLException | RuntimeException error) {
            conn.rollback();
            throw error;
        } finally {
            conn.setAutoCommit(true);
        }

    }
}
