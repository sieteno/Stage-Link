package stagelink;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import javax.servlet.http.HttpServletRequest;

public final class Shows {
    public record Zone(int id, int showId, String name, int capacity, int sold, int priceCents) {
        public int available() { return capacity - sold; }
    }
    public record Performance(int id, int producerId, String title, String description, String venue,
                              String address, LocalDateTime startsAt, LocalDateTime closesAt,
                              String status, int version, String company, List<Zone> zones) {
        public int capacity() { return zones.stream().mapToInt(Zone::capacity).sum(); }
        public int sold() { return zones.stream().mapToInt(Zone::sold).sum(); }
        public int available() { return capacity() - sold(); }
        public int fromPrice() { return zones.stream().filter(zone -> zone.available()>0).mapToInt(Zone::priceCents).min().orElseGet(() -> zones.stream().mapToInt(Zone::priceCents).min().orElse(0)); }
        public boolean accepting() { return "published".equals(status) && now().isBefore(closesAt); }
    }
    public record ZoneDraft(int id, String name, int capacity, int priceCents) {}
    public record EditorZone(String id, String name, String capacity, String price, int sold) {}
    public record Draft(String title, String description, String venue, String address,
                        LocalDateTime startsAt, LocalDateTime closesAt, String status, List<ZoneDraft> zones) {}

    private Shows() {}
    public static LocalDateTime now() { return LocalDateTime.now(ZoneId.of("America/Panama")); }
    public static String date(LocalDateTime value) {
        return value.format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy · HH:mm", Locale.forLanguageTag("es-PA")));
    }
    public static String money(long cents) { return "B/. " + BigDecimal.valueOf(cents, 2).toPlainString(); }
    private static String at(String[] values, int index, String fallback) {
        return values!=null && index<values.length ? values[index] : fallback;
    }
    public static List<EditorZone> editorZones(HttpServletRequest request, Performance show) {
        List<EditorZone> values=new ArrayList<>();
        String[] names=request.getParameterValues("zoneName");
        if ("POST".equals(request.getMethod()) && names!=null && names.length>0 && names.length<=10) {
            String[] ids=request.getParameterValues("zoneId"), capacities=request.getParameterValues("zoneCapacity"), prices=request.getParameterValues("zonePrice");
            for (int i=0;i<names.length;i++) {
                String id=at(ids,i,"0"); Zone previous=null;
                if (show!=null) for (Zone zone : show.zones()) if (Integer.toString(zone.id()).equals(id)) previous=zone;
                values.add(new EditorZone(id,previous!=null && previous.sold()>0?previous.name():names[i],
                        at(capacities,i,""),at(prices,i,""),previous==null?0:previous.sold()));
            }
        } else if (show!=null) {
            for (Zone zone : show.zones()) values.add(new EditorZone(Integer.toString(zone.id()),zone.name(),
                    Integer.toString(zone.capacity()),BigDecimal.valueOf(zone.priceCents(),2).toPlainString(),zone.sold()));
        } else values.add(new EditorZone("0","General","100","10.00",0));
        return values;
    }
    public static String statusLabel(Performance show) {
        if ("draft".equals(show.status())) return "Borrador";
        if (!show.accepting()) return "Ventas cerradas";
        return show.available() == 0 ? "Agotada" : "Venta abierta";
    }
    private static String bounded(String value, int max, boolean required, String label) {
        String text = value == null ? "" : value.trim();
        if (required && text.isEmpty() || text.length() > max) throw new IllegalArgumentException("Revisa " + label + ".");
        return text;
    }
    public static Draft readDraft(HttpServletRequest request) {
        String title = bounded(Web.field(request,"title"),200,true,"el nombre de la obra");
        String description = bounded(Web.field(request,"description"),12000,true,"la descripción");
        String venue = bounded(Web.field(request,"venue"),180,true,"el teatro");
        String address = bounded(Web.field(request,"address"),255,true,"la dirección");
        String status = Web.field(request,"status");
        if (!Set.of("draft","published","closed").contains(status)) throw new IllegalArgumentException("Selecciona un estado válido.");
        LocalDateTime start, close;
        try {
            start = LocalDateTime.parse(Web.field(request,"startsAt"));
            close = LocalDateTime.parse(Web.field(request,"closesAt"));
        } catch (RuntimeException error) { throw new IllegalArgumentException("Revisa las fechas y horas de la función."); }
        if (close.isAfter(start)) throw new IllegalArgumentException("El cierre de ventas no puede ser posterior al inicio de la función.");
        String[] ids = request.getParameterValues("zoneId");
        String[] names = request.getParameterValues("zoneName");
        String[] capacities = request.getParameterValues("zoneCapacity");
        String[] prices = request.getParameterValues("zonePrice");
        if (ids == null || names == null || capacities == null || prices == null || ids.length == 0 || ids.length > 10
                || ids.length != names.length || ids.length != capacities.length || ids.length != prices.length) {
            throw new IllegalArgumentException("Agrega entre una y diez zonas con su aforo y precio.");
        }
        List<ZoneDraft> zones = new ArrayList<>();
        Set<String> distinct = new HashSet<>();
        Set<Integer> distinctIds = new HashSet<>();
        for (int i = 0; i < ids.length; i++) {
            int id, capacity, cents;
            try {
                id = Integer.parseInt(ids[i]);
                capacity = Integer.parseInt(capacities[i]);
                cents = new BigDecimal(prices[i]).setScale(2,RoundingMode.UNNECESSARY).movePointRight(2).intValueExact();
            } catch (RuntimeException error) { throw new IllegalArgumentException("Cada zona necesita un aforo entero y un precio con hasta dos decimales."); }
            String name = bounded(names[i],80,true,"el nombre de la zona");
            String normalized = Normalizer.normalize(name,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);
            if (id < 0 || capacity < 1 || capacity > 10000 || cents < 0 || cents > 1000000
                    || !distinct.add(normalized) || id > 0 && !distinctIds.add(id)) {
                throw new IllegalArgumentException("Revisa las zonas: nombres distintos, aforo de 1 a 10000 y precio entre B/. 0.00 y B/. 10000.00.");
            }
            zones.add(new ZoneDraft(id,name,capacity,cents));
        }
        return new Draft(title,description,venue,address,start,close,status,List.copyOf(zones));
    }
    public static Performance find(Connection conn, int id) throws SQLException {
        try (PreparedStatement query = conn.prepareStatement(
                "SELECT f.*,u.nombre AS compania FROM funcion_teatro f JOIN usuario u ON u.id=f.productora_id WHERE f.id=?")) {
            query.setInt(1,id);
            try (ResultSet row = query.executeQuery()) { return row.next() ? performance(conn,row) : null; }
        }
    }
    private static Performance performance(Connection conn, ResultSet row) throws SQLException {
        int id = row.getInt("id");
        return new Performance(id,row.getInt("productora_id"),row.getString("titulo"),row.getString("descripcion"),
                row.getString("teatro"),row.getString("direccion"),row.getObject("inicio",LocalDateTime.class),
                row.getObject("cierre_ventas",LocalDateTime.class),row.getString("estado"),row.getInt("version"),
                row.getString("compania"),zones(conn,id,false));
    }
    public static List<Performance> list(Connection conn, Integer producerId) throws SQLException {
        List<Performance> items = new ArrayList<>();
        String condition = producerId == null ? "f.estado='published' AND f.cierre_ventas>?" : "f.productora_id=?";
        try (PreparedStatement query = conn.prepareStatement("SELECT f.*,u.nombre AS compania FROM funcion_teatro f "
                + "JOIN usuario u ON u.id=f.productora_id WHERE " + condition + " ORDER BY f.inicio,f.id DESC")) {
            if (producerId == null) query.setObject(1,now()); else query.setInt(1,producerId);
            try (ResultSet row = query.executeQuery()) { while (row.next()) items.add(performance(conn,row)); }
        }
        return items;
    }
    static List<Zone> zones(Connection conn, int showId, boolean lock) throws SQLException {
        List<Zone> items = new ArrayList<>();
        try (PreparedStatement query = conn.prepareStatement(
                "SELECT * FROM zona_funcion WHERE funcion_id=? ORDER BY id" + (lock ? " FOR UPDATE" : ""))) {
            query.setInt(1,showId);
            try (ResultSet row = query.executeQuery()) {
                while (row.next()) items.add(new Zone(row.getInt("id"),showId,row.getString("nombre"),row.getInt("capacidad"),
                        row.getInt("vendidas"),row.getInt("precio_centavos")));
            }
        }
        return items;
    }
    static void lock(Connection conn, int showId, Integer producerId) throws SQLException {
        String sql = "SELECT id FROM funcion_teatro WHERE id=?" + (producerId == null ? "" : " AND productora_id=?") + " FOR UPDATE";
        try (PreparedStatement query = conn.prepareStatement(sql)) {
            query.setInt(1,showId);
            if (producerId != null) query.setInt(2,producerId);
            try (ResultSet row = query.executeQuery()) { if (!row.next()) throw new IllegalArgumentException("No se encontró la función."); }
        }
    }
    public static int save(Connection conn, int producerId, int id, Draft draft) throws SQLException {
        if ("published".equals(draft.status()) && (!draft.startsAt().isAfter(now()) || !draft.closesAt().isAfter(now()))) {
            throw new IllegalArgumentException("La función y el cierre de ventas deben estar en el futuro para publicar.");
        }
        conn.setAutoCommit(false);
        try {
            Map<Integer,Zone> previous = new LinkedHashMap<>();
            if (id > 0) {
                lock(conn,id,producerId);
                Performance old = find(conn,id);
                for (Zone zone : zones(conn,id,true)) previous.put(zone.id(),zone);
                if (old.sold() > 0 && (!old.title().equals(draft.title()) || !old.venue().equals(draft.venue())
                        || !old.address().equals(draft.address()) || !old.startsAt().equals(draft.startsAt())
                        || "draft".equals(draft.status()))) {
                    throw new IllegalArgumentException("Una función con entradas vendidas conserva su nombre, teatro, dirección y fecha. Puedes ajustar descripción, precios, aforo o ventas.");
                }
            } else {
                if (!draft.startsAt().isAfter(now())) throw new IllegalArgumentException("La fecha de la función debe estar en el futuro.");
                for (ZoneDraft zone : draft.zones()) if (zone.id() != 0) throw new IllegalArgumentException("Revisa las zonas de la nueva función.");
            }
            String sql = id == 0
                    ? "INSERT INTO funcion_teatro (titulo,descripcion,teatro,direccion,inicio,cierre_ventas,estado,productora_id) VALUES (?,?,?,?,?,?,?,?)"
                    : "UPDATE funcion_teatro SET titulo=?,descripcion=?,teatro=?,direccion=?,inicio=?,cierre_ventas=?,estado=?,version=version+1 WHERE productora_id=? AND id=?";
            try (PreparedStatement query = conn.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)) {
                query.setString(1,draft.title()); query.setString(2,draft.description()); query.setString(3,draft.venue());
                query.setString(4,draft.address()); query.setObject(5,draft.startsAt()); query.setObject(6,draft.closesAt());
                query.setString(7,draft.status()); query.setInt(8,producerId);
                if (id > 0) query.setInt(9,id);
                query.executeUpdate();
                if (id == 0) try (ResultSet key = query.getGeneratedKeys()) { key.next(); id=key.getInt(1); }
            }
            Set<Integer> kept = new HashSet<>();
            // Rename via a temporary unique name, allowing two unsold zones to exchange names.
            for (ZoneDraft zone : draft.zones()) if (zone.id() > 0) {
                Zone old = previous.get(zone.id());
                if (old == null || zone.capacity() < old.sold()) throw new IllegalArgumentException("El aforo no puede ser menor que las entradas vendidas.");
                if (old.sold()>0 && !old.name().equals(zone.name())) throw new IllegalArgumentException("Una zona con entradas vendidas conserva su nombre.");
                kept.add(zone.id());
                try (PreparedStatement query = conn.prepareStatement("UPDATE zona_funcion SET nombre=? WHERE id=?")) {
                    query.setString(1,"Z-" + UUID.randomUUID()); query.setInt(2,zone.id()); query.executeUpdate();
                }
            }
            for (Zone old : previous.values()) if (!kept.contains(old.id())) {
                if (old.sold() > 0) throw new IllegalArgumentException("No puedes quitar una zona con entradas vendidas.");
                try (PreparedStatement query = conn.prepareStatement("DELETE FROM zona_funcion WHERE id=?")) {
                    query.setInt(1,old.id()); query.executeUpdate();
                }
            }
            for (ZoneDraft zone : draft.zones()) {
                String zoneSql = zone.id() == 0 ? "INSERT INTO zona_funcion (nombre,capacidad,precio_centavos,funcion_id) VALUES (?,?,?,?)"
                        : "UPDATE zona_funcion SET nombre=?,capacidad=?,precio_centavos=? WHERE funcion_id=? AND id=?";
                try (PreparedStatement query = conn.prepareStatement(zoneSql)) {
                    query.setString(1,zone.name()); query.setInt(2,zone.capacity()); query.setInt(3,zone.priceCents()); query.setInt(4,id);
                    if (zone.id()>0) query.setInt(5,zone.id());
                    query.executeUpdate();
                }
            }
            conn.commit();
            return id;
        } catch (SQLException | RuntimeException error) {
            try { conn.rollback(); } catch (SQLException rollback) { error.addSuppressed(rollback); }
            throw error;
        } finally { conn.setAutoCommit(true); }
    }
    public static void changeSales(Connection conn, int producerId, int showId, boolean open) throws SQLException {
        conn.setAutoCommit(false);
        try {
            lock(conn,showId,producerId);
            Performance show=find(conn,showId);
            if (open && (!show.startsAt().isAfter(now()) || !show.closesAt().isAfter(now()))) {
                throw new IllegalArgumentException("Actualiza las fechas antes de abrir las ventas de esta función.");
            }
            try (PreparedStatement query=conn.prepareStatement("UPDATE funcion_teatro SET estado=?,version=version+1 WHERE id=?")) {
                query.setString(1,open?"published":"closed"); query.setInt(2,showId); query.executeUpdate();
            }
            conn.commit();
        } catch (SQLException | RuntimeException error) {
            try { conn.rollback(); } catch (SQLException rollback) { error.addSuppressed(rollback); }
            throw error;
        } finally { conn.setAutoCommit(true); }
    }
}
