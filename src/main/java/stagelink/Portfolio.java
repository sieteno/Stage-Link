package stagelink;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class Portfolio {
    public static final int MAX_FILE = 10 * 1024 * 1024;
    public record Item(int id, String name, String type, String tags, String externalUrl, String filename, int size) {
        public String url() { return filename != null ? "material?id=" + id : externalUrl; }
    }
    public record FileData(int ownerId, String filename, String mime, byte[] data) {}
    private Portfolio() {}

    public static List<Item> list(Connection conn, int userId) throws SQLException {
        List<Item> items = new ArrayList<>();
        try (PreparedStatement query = conn.prepareStatement(
                "SELECT id, nombre, tipo_material, etiquetas, enlace_externo, nombre_archivo, tamano_archivo "
                + "FROM portafolio WHERE usuario_id = ? AND eliminado = FALSE ORDER BY id DESC")) {
            query.setInt(1, userId);
            try (ResultSet row = query.executeQuery()) {
                while (row.next()) items.add(new Item(row.getInt("id"), row.getString("nombre"), row.getString("tipo_material"),
                        row.getString("etiquetas"), row.getString("enlace_externo"), row.getString("nombre_archivo"), row.getInt("tamano_archivo")));
            }
        }
        return items;
    }

    public static void save(Connection conn, int userId, String name, String type, String tags,
                            String url, String filename, byte[] bytes) throws SQLException {
        if (name.isBlank() || name.length() > 200 || tags.length() > 255
                || !Set.of("image", "video", "document").contains(type)) {
            throw new IllegalArgumentException("Revisa el nombre, el tipo y las etiquetas del material.");
        }
        boolean file = filename != null && bytes != null && bytes.length > 0;
        if (file == !url.isEmpty()) throw new IllegalArgumentException("Elige un archivo o un enlace externo, uno de los dos.");
        if (url.length() > 2048 || !url.isEmpty() && !Web.httpLink(url)) {
            throw new IllegalArgumentException("El enlace debe empezar con https:// o http://.");
        }
        if (bytes != null && bytes.length > MAX_FILE) throw new IllegalArgumentException("El archivo debe pesar como máximo 10 MB.");
        String mime = file ? mime(filename, bytes) : null;
        if (file && !(type.equals("image") && mime.startsWith("image/")
                || type.equals("video") && mime.startsWith("video/")
                || type.equals("document") && !mime.startsWith("image/") && !mime.startsWith("video/"))) {
            throw new IllegalArgumentException("El tipo de material no coincide con el archivo seleccionado.");
        }
        conn.setAutoCommit(false);
        try {
            try (PreparedStatement lock = conn.prepareStatement("SELECT id FROM usuario WHERE id = ? FOR UPDATE")) {
                lock.setInt(1, userId);
                try (ResultSet row = lock.executeQuery()) {
                    if (!row.next()) throw new IllegalArgumentException("No se encontró la cuenta.");
                }
            }
            if (file) {
                try (PreparedStatement query = conn.prepareStatement("SELECT COALESCE(SUM(tamano_archivo),0) FROM portafolio WHERE usuario_id = ?")) {
                    query.setInt(1, userId);
                    try (ResultSet row = query.executeQuery()) {
                        row.next();
                        if (row.getLong(1) + bytes.length > 100L * 1024 * 1024) {
                            throw new IllegalArgumentException("Tu portafolio alcanzó 100 MB. Utiliza un enlace externo para este material.");
                        }
                    }
                }
            }
            try (PreparedStatement query = conn.prepareStatement(
                    "INSERT INTO portafolio (usuario_id,nombre,tipo_material,etiquetas,enlace_externo,archivo,nombre_archivo,mime_archivo,tamano_archivo) "
                    + "VALUES (?,?,?,?,?,?,?,?,?)")) {
                query.setInt(1, userId);
                query.setString(2, name);
                query.setString(3, type);
                query.setString(4, tags);
                query.setString(5, url);
                query.setBytes(6, file ? bytes : null);
                query.setString(7, file ? cleanFilename(filename) : null);
                query.setString(8, mime);
                query.setInt(9, file ? bytes.length : 0);
                query.executeUpdate();
            }
            conn.commit();
        } catch (SQLException | RuntimeException error) {
            conn.rollback();
            throw error;
        } finally { conn.setAutoCommit(true); }
    }

    public static void remove(Connection conn, int userId, int id) throws SQLException {
        try (PreparedStatement query = conn.prepareStatement(
                "UPDATE portafolio SET eliminado = TRUE WHERE id = ? AND usuario_id = ?")) {
            query.setInt(1, id);
            query.setInt(2, userId);
            if (query.executeUpdate() == 0) throw new IllegalArgumentException("No se encontró el material en tu portafolio.");
        }
    }

    public static FileData file(Connection conn, int viewerId, int id) throws SQLException {
        String sql = "SELECT usuario_id,nombre_archivo,mime_archivo,archivo FROM portafolio m WHERE id = ? AND "
                + "(usuario_id = ? OR EXISTS (SELECT 1 FROM postulacion p JOIN audicion a ON a.id = p.audicion_id "
                + "WHERE p.actor_id = m.usuario_id AND a.productora_id = ? "
                + "AND JSON_CONTAINS(COALESCE(p.materiales_json,'[]'),JSON_OBJECT('id',?))))";
        try (PreparedStatement query = conn.prepareStatement(sql)) {
            query.setInt(1, id);
            query.setInt(2, viewerId);
            query.setInt(3, viewerId);
            query.setString(4, Integer.toString(id));
            try (ResultSet row = query.executeQuery()) {
                return row.next() && row.getString("nombre_archivo") != null
                        ? new FileData(row.getInt("usuario_id"), row.getString("nombre_archivo"),
                            row.getString("mime_archivo"), row.getBytes("archivo")) : null;
            }
        }
    }

    private static String cleanFilename(String filename) {
        String clean = filename.replace('\\','/').substring(filename.replace('\\','/').lastIndexOf('/') + 1)
                .replaceAll("[\\p{Cntrl}]", "").trim();
        return clean.length() > 200 ? clean.substring(clean.length() - 200) : clean;
    }

    private static boolean starts(byte[] bytes, int... header) {
        if (bytes.length < header.length) return false;
        for (int i = 0; i < header.length; i++) if ((bytes[i] & 255) != header[i]) return false;
        return true;
    }

    private static String mime(String filename, byte[] bytes) {
        String lower = filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png") && starts(bytes,137,80,78,71,13,10,26,10)) return "image/png";
        if ((lower.endsWith(".jpg") || lower.endsWith(".jpeg")) && starts(bytes,255,216,255)) return "image/jpeg";
        if (lower.endsWith(".gif") && starts(bytes,71,73,70,56)) return "image/gif";
        if (lower.endsWith(".webp") && starts(bytes,82,73,70,70) && bytes.length > 12
                && new String(bytes,8,4,java.nio.charset.StandardCharsets.US_ASCII).equals("WEBP")) return "image/webp";
        if (lower.endsWith(".pdf") && starts(bytes,37,80,68,70,45)) return "application/pdf";
        if (lower.endsWith(".docx") && starts(bytes,80,75,3,4)) return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        if (lower.endsWith(".doc") && starts(bytes,208,207,17,224,161,177,26,225)) return "application/msword";
        if (lower.endsWith(".mp4") && bytes.length > 12
                && new String(bytes,4,4,java.nio.charset.StandardCharsets.US_ASCII).equals("ftyp")) return "video/mp4";
        if (lower.endsWith(".webm") && starts(bytes,26,69,223,163)) return "video/webm";
        if (lower.endsWith(".mp3") && (starts(bytes,73,68,51) || bytes.length > 2 && (bytes[0]&255)==255 && (bytes[1]&224)==224)) return "audio/mpeg";
        if (lower.endsWith(".wav") && starts(bytes,82,73,70,70) && bytes.length > 12
                && new String(bytes,8,4,java.nio.charset.StandardCharsets.US_ASCII).equals("WAVE")) return "audio/wav";
        if (lower.endsWith(".ogg") && starts(bytes,79,103,103,83)) return "audio/ogg";
        throw new IllegalArgumentException("Formato no admitido o archivo dañado. Usa PNG, JPG, WebP, GIF, MP4, WebM, MP3, WAV, OGG, PDF, DOC o DOCX.");
    }
}
