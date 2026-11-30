package stagelink;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.servlet.http.HttpServletRequest;

public final class Accounts {
    public record ProducerProfile(String companyType, String companySize, String contactName,
                                  String contactEmail, String website, String avatar) {
        public static ProducerProfile empty() {
            return new ProducerProfile("", "", "", "", "", "");
        }

        public static ProducerProfile read(String json) {
            if (json == null || json.isBlank()) return empty();
            try {
                ProducerProfile profile = Casting.JSON.fromJson(json, ProducerProfile.class);
                return profile == null ? empty() : profile;
            } catch (com.google.gson.JsonParseException error) {
                return empty();
            }
        }

        public static ProducerProfile fromRequest(HttpServletRequest request, ProducerProfile previous) {
            String size = field(request, "companySize", previous.companySize(), 40);
            if (!Set.of("", "Independiente", "Pequeña", "Mediana", "Grande").contains(size)) {
                throw new IllegalArgumentException("Selecciona un tamaño de compañía válido.");
            }
            String email = field(request, "contactEmail", previous.contactEmail(), 254);
            if (!email.isEmpty() && !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
                throw new IllegalArgumentException("Revisa el correo de contacto.");
            }
            String website = field(request, "website", previous.website(), 2048);
            if (!website.isEmpty() && !Web.httpLink(website)) {
                throw new IllegalArgumentException("El sitio web debe empezar con https:// o http://.");
            }
            return new ProducerProfile(field(request, "companyType", previous.companyType(), 120), size,
                    field(request, "contactName", previous.contactName(), 160), email, website,
                    ActorProfile.checkedAvatar(field(request, "avatar", previous.avatar(), 700_000)));
        }
    }

    public record Plan(String id, String name, int price, int months, String period,
                       List<String> features, boolean highlight) {}

    public record Subscription(boolean active, String planId, String planName, int price,
                               String startedAt, String renewsAt, String last4, String reference, boolean test) {
        public boolean current() {
            try {
                return active && Instant.parse(renewsAt).isAfter(Instant.now());
            } catch (RuntimeException error) {
                return false;
            }
        }
    }

    private static final List<String> FEATURES = List.of("Publica convocatorias",
            "Gestiona roles y postulaciones", "Revisa materiales de los artistas",
            "Recibe notificaciones de nuevas postulaciones");
    public static final List<Plan> PLANS = List.of(
            new Plan("monthly", "Plan Mensual", 25, 1, "por mes", FEATURES, false),
            new Plan("annual", "Plan Anual", 240, 12, "por año", FEATURES, true));

    private Accounts() {}

    private static String field(HttpServletRequest request, String name, String previous, int max) {
        String value = request.getParameter(name) == null ? previous : Web.field(request, name);
        if (value == null) value = "";
        if (value.length() > max) throw new IllegalArgumentException("Un dato de la compañía es demasiado extenso.");
        return value;
    }

    public static Subscription subscription(Connection conn, int userId) throws SQLException {
        try (PreparedStatement query = conn.prepareStatement("SELECT suscripcion_json FROM usuario WHERE id = ?")) {
            query.setInt(1, userId);
            try (ResultSet row = query.executeQuery()) {
                return row.next() ? readSubscription(row.getString(1)) : null;
            }
        }
    }

    private static Subscription readSubscription(String json) {
        try {
            return json == null || json.isBlank() ? null : Casting.JSON.fromJson(json, Subscription.class);
        } catch (com.google.gson.JsonParseException error) {
            return null;
        }
    }

    public static void requireSubscription(Connection conn, int userId) throws SQLException {
        Subscription current = subscription(conn, userId);
        if (current == null || !current.current()) {
            throw new IllegalArgumentException("Activa tu suscripción de prueba antes de publicar o reabrir una convocatoria.");
        }
    }

    public static Subscription changeSubscription(Connection conn, int userId, String action, String planId) throws SQLException {
        Plan plan = "activate".equals(action)
                ? PLANS.stream().filter(item -> item.id().equals(planId)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Selecciona un plan válido.")) : null;
        if (!Set.of("activate", "cancel").contains(action)) {
            throw new IllegalArgumentException("La acción de suscripción no es válida.");
        }
        conn.setAutoCommit(false);
        try {
            Subscription previous;
            try (PreparedStatement lock = conn.prepareStatement(
                    "SELECT suscripcion_json FROM usuario WHERE id = ? AND rol = 'producer' FOR UPDATE")) {
                lock.setInt(1, userId);
                try (ResultSet row = lock.executeQuery()) {
                    if (!row.next()) throw new IllegalArgumentException("No se encontró la cuenta de productora.");
                    previous = readSubscription(row.getString(1));
                }
            }
            Subscription updated;
            if (plan != null) {
                if (previous != null && previous.current()) {
                    conn.commit();
                    return previous;
                }
                ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
                updated = new Subscription(true, plan.id(), plan.name(), plan.price(),
                        now.toInstant().toString(), now.plusMonths(plan.months()).toInstant().toString(),
                        "4242", "TEST-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase(), true);
            } else {
                updated = previous == null ? null : new Subscription(false, previous.planId(), previous.planName(),
                        previous.price(), previous.startedAt(), previous.renewsAt(), previous.last4(), previous.reference(), true);
            }
            try (PreparedStatement query = conn.prepareStatement("UPDATE usuario SET suscripcion_json = ? WHERE id = ?")) {
                query.setString(1, updated == null ? null : Casting.JSON.toJson(updated));
                query.setInt(2, userId);
                query.executeUpdate();
            }
            conn.commit();
            return updated;
        } catch (SQLException | RuntimeException error) {
            conn.rollback();
            throw error;
        } finally {
            conn.setAutoCommit(true);
        }
    }

    public static Map<String, Object> state(Connection conn, int userId) throws SQLException {
        try (PreparedStatement query = conn.prepareStatement(
                "SELECT nombre, ciudad, biografia, telefono, perfil_productora_json, suscripcion_json FROM usuario WHERE id = ?")) {
            query.setInt(1, userId);
            try (ResultSet row = query.executeQuery()) {
                if (!row.next()) throw new SQLException("No se encontró la cuenta.");
                ProducerProfile profile = ProducerProfile.read(row.getString("perfil_productora_json"));
                Map<String, Object> company = new LinkedHashMap<>();
                company.put("displayName", row.getString("nombre"));
                company.put("name", row.getString("nombre"));
                company.put("city", row.getString("ciudad"));
                company.put("bio", row.getString("biografia"));
                company.put("description", row.getString("biografia"));
                company.put("phone", row.getString("telefono"));
                company.put("companyType", profile.companyType());
                company.put("companySize", profile.companySize());
                company.put("contactName", profile.contactName());
                company.put("contactEmail", profile.contactEmail());
                company.put("website", profile.website());
                company.put("avatar", profile.avatar());
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("company", company);
                result.put("subscription", readSubscription(row.getString("suscripcion_json")));
                result.put("plans", PLANS);
                return result;
            }
        }
    }
}
