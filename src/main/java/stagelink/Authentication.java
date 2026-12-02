package stagelink;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.*;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

/** Conserva la sesión Java; el servicio interno PHP comprueba y registra las cuentas. */
public final class Authentication {
    public record User(int id, String name, String role, boolean hasAvatar) {}
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).followRedirects(HttpClient.Redirect.NEVER).build();
    private Authentication() {}

    public static boolean usesPhp() {
        String endpoint=System.getenv("PHP_AUTH_URL");
        return endpoint!=null && !endpoint.isBlank();
    }

    private record Reply(int status, JsonObject body) {}
    private static Reply php(String script, Map<String,?> payload) throws SQLException {
        String endpoint=System.getenv("PHP_AUTH_URL"),token=System.getenv("PHP_AUTH_TOKEN");
        if (token==null || token.length()<32) throw new SQLException("Falta configurar el acceso interno a PHP.");
        try {
            String url=endpoint.replaceAll("/+$","")+"/"+script;
            URI target=URI.create(url);
            if (!Set.of("http","https").contains(target.getScheme()) || target.getHost()==null) {
                throw new IllegalArgumentException("Dirección interna no válida.");
            }
            HttpRequest request=HttpRequest.newBuilder(target).timeout(Duration.ofSeconds(15))
                    .header("Content-Type","application/json; charset=UTF-8")
                    .header("Accept","application/json").header("X-StageLink-Token",token)
                    .POST(HttpRequest.BodyPublishers.ofString(Casting.JSON.toJson(payload))).build();
            HttpResponse<String> response=HTTP.send(request,HttpResponse.BodyHandlers.ofString());
            if (response.body().length()>65536) throw new IOException("La respuesta de cuentas supera el límite.");
            JsonObject result=JsonParser.parseString(response.body()).getAsJsonObject();
            return new Reply(response.statusCode(),result);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt(); throw new SQLException("Se interrumpió el acceso al servicio de cuentas.",error);
        } catch (IOException | RuntimeException error) {
            throw new SQLException("No se pudo consultar el servicio PHP de cuentas.",error);
        }
    }
    private static void ensureSchema() throws SQLException {
        try (Connection ignored=Database.open()) { /* La inicialización también conserva las bases existentes. */ }
    }

    public static User login(String email, String password) throws Exception {
        if (password==null || password.isEmpty()) return null;
        if (usesPhp()) {
            ensureSchema();
            Reply reply=php("login.php",Map.of("correo",email,"clave",password));
            if (reply.status()==401) return null;
            if (reply.status()!=200 || !reply.body().has("user")) throw new SQLException("PHP no pudo comprobar la cuenta.");
            try {
                JsonObject data=reply.body().getAsJsonObject("user");
                User user=new User(data.get("id").getAsInt(),data.get("name").getAsString(),
                        data.get("role").getAsString(),data.get("hasAvatar").getAsBoolean());
                if (user.id()<1 || !Set.of("actor","producer").contains(user.role())) throw new IllegalArgumentException();
                return user;
            } catch (RuntimeException error) { throw new SQLException("La respuesta de cuentas no es válida.",error); }
        }
        // Permite seguir trabajando en Eclipse cuando no se configura el servicio PHP local.
        try (Connection conn=Database.open(); PreparedStatement query=conn.prepareStatement(
                "SELECT id,nombre,rol,hash_contrasena,perfil_actor_json,perfil_productora_json FROM usuario WHERE correo=?")) {
            query.setString(1,email);
            try (ResultSet row=query.executeQuery()) {
                if (!row.next() || !Passwords.matches(password,row.getString("hash_contrasena"))) return null;
                int id=row.getInt("id"); String role=row.getString("rol"),stored=row.getString("hash_contrasena");
                if (!Set.of("actor","producer").contains(role)) return null;
                String avatar="producer".equals(role)
                        ? Accounts.ProducerProfile.read(row.getString("perfil_productora_json")).avatar()
                        : ActorProfile.read(row.getString("perfil_actor_json")).avatar();
                User user=new User(id,row.getString("nombre"),role,avatar!=null && !avatar.isEmpty());
                if (Passwords.isLegacy(stored)) {
                    try (PreparedStatement upgrade=conn.prepareStatement(
                            "UPDATE usuario SET hash_contrasena=? WHERE id=? AND hash_contrasena=?")) {
                        upgrade.setString(1,Passwords.hash(password)); upgrade.setInt(2,id);
                        upgrade.setString(3,stored); upgrade.executeUpdate();
                    }
                }
                return user;
            }
        }
    }

    public static void register(String name, String role, String email, String password) throws Exception {
        if (name.isEmpty() || name.length()>80 || email.length()>254
                || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+") || !Set.of("actor","producer").contains(role)) {
            throw new IllegalArgumentException("Revisa el nombre, el correo y el tipo de cuenta.");
        }
        if (!Passwords.validNewPassword(password)) throw new IllegalArgumentException("Revisa la contraseña.");
        if (usesPhp()) {
            ensureSchema();
            Reply reply=php("registro.php",Map.of("nombre",name,"rol",role,"correo",email,"clave",password));
            if (reply.status()==409) throw new SQLIntegrityConstraintViolationException("El correo ya está registrado.");
            if (reply.status()!=201) throw new SQLException("PHP no pudo registrar la cuenta.");
            return;
        }
        try (Connection conn=Database.open(); PreparedStatement query=conn.prepareStatement(
                "INSERT INTO usuario (nombre,rol,correo,hash_contrasena) VALUES (?,?,?,?)")) {
            query.setString(1,name); query.setString(2,role); query.setString(3,email);
            query.setString(4,Passwords.hash(password)); query.executeUpdate();
        }
    }
}
