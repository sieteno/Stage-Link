package stagelink;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import javax.servlet.http.HttpServletRequest;

public final class Ticketing {
    public record Line(int zoneId, String zoneName, int quantity, int priceCents) {
        public int subtotal() { return quantity * priceCents; }
    }
    public record Quote(Shows.Performance show, List<Line> lines, int quantity, int totalCents) {}
    public record Entry(long id, String code, int zoneId, String zoneName, int number,
                        int priceCents, String state, LocalDateTime usedAt) {}
    public record Receipt(long id, int showId, int producerId, Integer userId, String code, String sessionHash,
                          String buyerName, String buyerEmail, int quantity, int totalCents, String title,
                          String venue, String address, LocalDateTime startsAt, LocalDateTime boughtAt,
                          String paymentReference, List<Entry> entries) {}
    public record Purchase(Receipt receipt, boolean created) {}
    public record OrderPage(List<Receipt> orders, int total, int page, int size) {
        public int pages() { return Math.max(1,(total+size-1)/size); }
    }
    public record Admission(String ticketCode, String buyerName, String title, String zoneName, int number, LocalDateTime usedAt) {}
    public static class CheckoutError extends IllegalArgumentException {
        private final int status;
        public CheckoutError(int status, String message) { super(message); this.status=status; }
        public int status() { return status; }
    }
    private Ticketing() {}

    public static Map<Integer,Integer> readCart(HttpServletRequest request) {
        Map<Integer,Integer> cart = new TreeMap<>();
        try {
            for (String key : Collections.list(request.getParameterNames())) {
                if (!key.startsWith("qty_")) continue;
                if (!key.matches("qty_[1-9][0-9]*") || request.getParameterValues(key).length!=1) throw new IllegalArgumentException();
                int id=Integer.parseInt(key.substring(4)), quantity=Integer.parseInt(request.getParameter(key));
                if (quantity<0 || quantity>10) throw new IllegalArgumentException();
                if (quantity>0) cart.put(id,quantity);
            }
        } catch (RuntimeException error) { throw new IllegalArgumentException("Revisa las cantidades de entradas."); }
        int count=cart.values().stream().mapToInt(Integer::intValue).sum();
        if (count<1 || count>10) throw new IllegalArgumentException("Selecciona entre una y diez entradas por compra.");
        return cart;
    }
    public static Quote quote(Connection conn, int showId, Map<Integer,Integer> cart) throws SQLException {
        Shows.Performance show=Shows.find(conn,showId);
        if (show==null || !show.accepting()) throw new CheckoutError(409,"Las ventas de esta función no están disponibles.");
        List<Line> lines=new ArrayList<>();
        Map<Integer,Shows.Zone> zones=new HashMap<>();
        show.zones().forEach(zone -> zones.put(zone.id(),zone));
        int quantity=0,total=0;
        for (Map.Entry<Integer,Integer> selected : new TreeMap<>(cart).entrySet()) {
            Shows.Zone zone=zones.get(selected.getKey());
            int count=selected.getValue();
            if (zone==null || count<1 || count>10) throw new IllegalArgumentException("Revisa las zonas seleccionadas.");
            if (count>zone.available()) throw new CheckoutError(409,"No quedan suficientes lugares en " + zone.name() + ". Actualiza tu selección.");
            lines.add(new Line(zone.id(),zone.name(),count,zone.priceCents()));
            quantity+=count; total=Math.addExact(total,Math.multiplyExact(count,zone.priceCents()));
        }
        if (quantity<1 || quantity>10) throw new IllegalArgumentException("Selecciona entre una y diez entradas por compra.");
        return new Quote(show,List.copyOf(lines),quantity,total);
    }
    private static String name(String value) {
        String result=value==null?"":value.trim();
        if (result.isEmpty() || result.length()>100) throw new IllegalArgumentException("Escribe el nombre de la persona compradora, hasta 100 caracteres.");
        return result;
    }
    private static String email(String value) {
        String result=value==null?"":value.trim().toLowerCase(Locale.ROOT);
        if (result.length()>254 || !result.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) throw new IllegalArgumentException("Escribe un correo electrónico válido.");
        return result;
    }

    /**
     * Compra atómica: bloqueo del aforo, compra, localidades, entradas y pago.
     * El pago es una simulación académica. Ningún proveedor externo recibe dinero.
     */
    public static Purchase purchase(Connection conn, TicketSession.Viewer viewer, TicketSession.Intent intent,
                                    String buyerName, String buyerEmail, String paymentScenario) throws SQLException {
        String cleanName=name(buyerName), cleanEmail=email(buyerEmail);
        if (!Set.of("approved","declined").contains(paymentScenario)) throw new IllegalArgumentException("Selecciona un resultado de pago de prueba.");
        Quote quoted=intent.quote();
        conn.setAutoCommit(false);
        try {
            // Bloqueo común para compras y cambios de la productora: nunca se sobrevende el aforo.
            Shows.lock(conn,quoted.show().id(),null);
            try (PreparedStatement prior=conn.prepareStatement(
                    "SELECT id,sesion_hash FROM compra_entrada WHERE clave_solicitud=?")) {
                prior.setString(1,intent.id());
                try (ResultSet row=prior.executeQuery()) {
                    if (row.next()) {
                        if (!row.getString("sesion_hash").equals(viewer.sessionHash())) throw new CheckoutError(409,"La solicitud ya se utilizó.");
                        Receipt previous=receiptById(conn,row.getLong("id"));
                        conn.commit();
                        return new Purchase(previous,false);
                    }
                }
            }
            Shows.Performance current=Shows.find(conn,quoted.show().id());
            if (!current.accepting()) throw new CheckoutError(409,"Las ventas de esta función se cerraron. No se confirmó ninguna compra.");
            if (current.version()!=quoted.show().version()) {
                throw new CheckoutError(409,"La función se actualizó. Vuelve a revisar la selección antes de pagar.");
            }
            Map<Integer,Shows.Zone> locked=new LinkedHashMap<>();
            for (Shows.Zone zone : Shows.zones(conn,current.id(),true)) locked.put(zone.id(),zone);
            int total=0,quantity=0;
            for (Line line : quoted.lines()) {
                Shows.Zone zone=locked.get(line.zoneId());
                if (zone==null || line.quantity()<1 || line.quantity()>zone.available()) {
                    throw new CheckoutError(409,"No quedan suficientes lugares en " + line.zoneName() + ". No se confirmó ninguna compra.");
                }
                if (zone.priceCents()!=line.priceCents() || !zone.name().equals(line.zoneName())) {
                    throw new CheckoutError(409,"Las zonas o los precios cambiaron. Vuelve a revisar tu selección.");
                }
                total=Math.addExact(total,Math.multiplyExact(zone.priceCents(),line.quantity()));
                quantity+=line.quantity();
            }
            if (quantity<1 || quantity>10 || total!=quoted.totalCents() || quantity!=quoted.quantity()) {
                throw new IllegalArgumentException("Revisa el resumen de entradas.");
            }
            long purchaseId;
            String purchaseCode=TicketSession.code("SL-");
            try (PreparedStatement insert=conn.prepareStatement(
                    "INSERT INTO compra_entrada (funcion_id,usuario_id,codigo,clave_solicitud,sesion_hash,comprador_nombre,"
                    + "comprador_correo,cantidad,total_centavos,obra_titulo,obra_teatro,obra_direccion,obra_inicio) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                insert.setInt(1,current.id());
                if (viewer.userId()>0) insert.setInt(2,viewer.userId()); else insert.setNull(2,Types.INTEGER);
                insert.setString(3,purchaseCode); insert.setString(4,intent.id()); insert.setString(5,viewer.sessionHash());
                insert.setString(6,cleanName); insert.setString(7,cleanEmail); insert.setInt(8,quantity); insert.setInt(9,total);
                insert.setString(10,current.title()); insert.setString(11,current.venue()); insert.setString(12,current.address());
                insert.setObject(13,current.startsAt()); insert.executeUpdate();
                try (ResultSet keys=insert.getGeneratedKeys()) { keys.next(); purchaseId=keys.getLong(1); }
            }
            for (Line line : quoted.lines()) {
                Shows.Zone zone=locked.get(line.zoneId());
                try (PreparedStatement update=conn.prepareStatement(
                        "UPDATE zona_funcion SET vendidas=vendidas+? WHERE id=? AND vendidas+?<=capacidad")) {
                    update.setInt(1,line.quantity()); update.setInt(2,line.zoneId()); update.setInt(3,line.quantity());
                    if (update.executeUpdate()!=1) throw new CheckoutError(409,"La disponibilidad cambió. No se confirmó ninguna compra.");
                }
                try (PreparedStatement insert=conn.prepareStatement(
                        "INSERT INTO entrada_obra (compra_id,zona_id,codigo,zona_nombre,numero,precio_centavos) VALUES (?,?,?,?,?,?)")) {
                    for (int i=1;i<=line.quantity();i++) {
                        insert.setLong(1,purchaseId); insert.setInt(2,zone.id()); insert.setString(3,TicketSession.code("ENT-"));
                        insert.setString(4,zone.name()); insert.setInt(5,zone.sold()+i); insert.setInt(6,zone.priceCents());
                        insert.addBatch();
                    }
                    insert.executeBatch();
                }
            }
            try (PreparedStatement insert=conn.prepareStatement(
                    "INSERT INTO pago_entrada (compra_id,referencia,importe_centavos,resultado,modo_prueba) VALUES (?,?,?,?,TRUE)")) {
                insert.setLong(1,purchaseId); insert.setString(2,TicketSession.code("PRUEBA-"));
                insert.setInt(3,total); insert.setString(4,paymentScenario); insert.executeUpdate();
            }
            if ("declined".equals(paymentScenario)) {
                // Esta salida sucede DESPUÉS de escribir, para demostrar la reversión completa.
                throw new CheckoutError(402,"El pago de prueba fue rechazado. No se confirmó la compra ni se ocuparon lugares. Puedes volver a intentarlo.");
            }
            Receipt result=receiptById(conn,purchaseId);
            conn.commit();
            return new Purchase(result,true);
        } catch (SQLException | RuntimeException error) {
            try { conn.rollback(); } catch (SQLException rollback) { error.addSuppressed(rollback); }
            throw error;
        } finally { conn.setAutoCommit(true); }
    }

    private static final String RECEIPT_SQL = "SELECT c.*,f.productora_id,p.referencia AS referencia_pago FROM compra_entrada c "
            + "JOIN funcion_teatro f ON f.id=c.funcion_id JOIN pago_entrada p ON p.compra_id=c.id AND p.resultado='approved' ";
    private static Receipt receipt(Connection conn, ResultSet row) throws SQLException {
        long id=row.getLong("id");
        return new Receipt(id,row.getInt("funcion_id"),row.getInt("productora_id"),
                (Integer) row.getObject("usuario_id"),row.getString("codigo"),row.getString("sesion_hash"),
                row.getString("comprador_nombre"),row.getString("comprador_correo"),row.getInt("cantidad"),
                row.getInt("total_centavos"),row.getString("obra_titulo"),row.getString("obra_teatro"),row.getString("obra_direccion"),
                row.getObject("obra_inicio",LocalDateTime.class),panama(row.getTimestamp("fecha")),row.getString("referencia_pago"),entries(conn,id));
    }
    private static LocalDateTime panama(Timestamp value) {
        return value==null?null:value.toInstant().atZone(ZoneId.of("America/Panama")).toLocalDateTime();
    }
    private static List<Entry> entries(Connection conn, long purchaseId) throws SQLException {
        List<Entry> items=new ArrayList<>();
        try (PreparedStatement query=conn.prepareStatement("SELECT * FROM entrada_obra WHERE compra_id=? ORDER BY id")) {
            query.setLong(1,purchaseId);
            try (ResultSet row=query.executeQuery()) {
                while (row.next()) items.add(new Entry(row.getLong("id"),row.getString("codigo"),row.getInt("zona_id"),
                        row.getString("zona_nombre"),row.getInt("numero"),row.getInt("precio_centavos"),row.getString("estado"),
                        panama(row.getTimestamp("utilizada"))));
            }
        }
        return List.copyOf(items);
    }
    private static Receipt receiptById(Connection conn, long id) throws SQLException {
        try (PreparedStatement query=conn.prepareStatement(RECEIPT_SQL+"WHERE c.id=?")) {
            query.setLong(1,id);
            try (ResultSet row=query.executeQuery()) {
                if (!row.next()) throw new SQLException("No se encontró el comprobante de una compra confirmada.");
                return receipt(conn,row);
            }
        }
    }
    private static String viewerWhere(TicketSession.Viewer viewer, boolean staff) {
        String recovered=viewer.recovered().isEmpty()?"":" OR c.id IN ("+String.join(",",Collections.nCopies(viewer.recovered().size(),"?"))+")";
        return "(c.sesion_hash=? OR c.usuario_id=?" + (staff?" OR f.productora_id=?":"") + recovered + ")";
    }
    private static int bindViewer(PreparedStatement query, int index, TicketSession.Viewer viewer, boolean staff) throws SQLException {
        query.setString(index++,viewer.sessionHash()); query.setInt(index++,viewer.userId()>0?viewer.userId():-1);
        if (staff) query.setInt(index++,viewer.producer()?viewer.userId():-1);
        for (long id : viewer.recovered()) query.setLong(index++,id);
        return index;
    }
    public static Receipt find(Connection conn, TicketSession.Viewer viewer, String code) throws SQLException {
        if (code==null || !code.matches("SL-[A-F0-9]{24}")) return null;
        try (PreparedStatement query=conn.prepareStatement(RECEIPT_SQL+"WHERE c.codigo=? AND "+viewerWhere(viewer,true))) {
            query.setString(1,code); bindViewer(query,2,viewer,true);
            try (ResultSet row=query.executeQuery()) { return row.next()?receipt(conn,row):null; }
        }
    }
    public static Long recover(Connection conn, String code, String buyerEmail) throws SQLException {
        String cleanEmail=email(buyerEmail), cleanCode=code==null?"":code.trim().toUpperCase(Locale.ROOT);
        if (!cleanCode.matches("SL-[A-F0-9]{24}")) return null;
        try (PreparedStatement query=conn.prepareStatement(
                "SELECT c.id FROM compra_entrada c JOIN pago_entrada p ON p.compra_id=c.id AND p.resultado='approved' "
                + "WHERE c.codigo=? AND c.comprador_correo=?")) {
            query.setString(1,cleanCode); query.setString(2,cleanEmail);
            try (ResultSet row=query.executeQuery()) { return row.next()?row.getLong(1):null; }
        }
    }
    public static OrderPage myOrders(Connection conn, TicketSession.Viewer viewer, int requestedPage) throws SQLException {
        String condition=viewerWhere(viewer,false);
        int total;
        try (PreparedStatement query=conn.prepareStatement("SELECT COUNT(*) FROM compra_entrada c WHERE "+condition)) {
            bindViewer(query,1,viewer,false);
            try (ResultSet row=query.executeQuery()) { row.next(); total=row.getInt(1); }
        }
        int page=Math.max(1,Math.min(requestedPage,Math.max(1,(total+19)/20)));
        List<Receipt> items=new ArrayList<>();
        try (PreparedStatement query=conn.prepareStatement(RECEIPT_SQL+"WHERE "+condition+" ORDER BY c.id DESC LIMIT 20 OFFSET ?")) {
            int last=bindViewer(query,1,viewer,false); query.setInt(last,(page-1)*20);
            try (ResultSet row=query.executeQuery()) { while (row.next()) items.add(receipt(conn,row)); }
        }
        return new OrderPage(List.copyOf(items),total,page,20);
    }
    public static OrderPage sales(Connection conn, int producerId, int showId, int requestedPage) throws SQLException {
        Shows.Performance show=Shows.find(conn,showId);
        if (show==null || show.producerId()!=producerId) throw new IllegalArgumentException("No se encontró la función de tu productora.");
        int total;
        try (PreparedStatement query=conn.prepareStatement("SELECT COUNT(*) FROM compra_entrada WHERE funcion_id=?")) {
            query.setInt(1,showId);
            try (ResultSet row=query.executeQuery()) { row.next(); total=row.getInt(1); }
        }
        int page=Math.max(1,Math.min(requestedPage,Math.max(1,(total+19)/20)));
        List<Receipt> items=new ArrayList<>();
        try (PreparedStatement query=conn.prepareStatement(RECEIPT_SQL+"WHERE c.funcion_id=? ORDER BY c.id DESC LIMIT 20 OFFSET ?")) {
            query.setInt(1,showId); query.setInt(2,(page-1)*20);
            try (ResultSet row=query.executeQuery()) { while (row.next()) items.add(receipt(conn,row)); }
        }
        return new OrderPage(List.copyOf(items),total,page,20);
    }
    public static Admission admit(Connection conn, int producerId, int showId, String code) throws SQLException {
        if (code==null || !code.matches("ENT-[A-F0-9]{24}")) throw new IllegalArgumentException("Escribe un código de entrada válido.");
        conn.setAutoCommit(false);
        try {
            String sql="SELECT e.*,c.comprador_nombre,c.obra_titulo,c.funcion_id FROM entrada_obra e "
                    + "JOIN compra_entrada c ON c.id=e.compra_id JOIN funcion_teatro f ON f.id=c.funcion_id "
                    + "WHERE e.codigo=? AND f.productora_id=? FOR UPDATE";
            Admission result;
            long id;
            try (PreparedStatement query=conn.prepareStatement(sql)) {
                query.setString(1,code); query.setInt(2,producerId);
                try (ResultSet row=query.executeQuery()) {
                    if (!row.next() || showId>0 && row.getInt("funcion_id")!=showId) throw new IllegalArgumentException("La entrada no pertenece a la función seleccionada de tu productora.");
                    if (!"valid".equals(row.getString("estado"))) throw new CheckoutError(409,"Esta entrada ya fue utilizada. No se registró un segundo acceso.");
                    id=row.getLong("id");
                    result=new Admission(code,row.getString("comprador_nombre"),row.getString("obra_titulo"),row.getString("zona_nombre"),row.getInt("numero"),Shows.now());
                }
            }
            try (PreparedStatement query=conn.prepareStatement(
                    "UPDATE entrada_obra SET estado='used',utilizada=CURRENT_TIMESTAMP WHERE id=? AND estado='valid'")) {
                query.setLong(1,id);
                if (query.executeUpdate()!=1) throw new CheckoutError(409,"Esta entrada ya fue utilizada.");
            }
            conn.commit();
            return result;
        } catch (SQLException | RuntimeException error) {
            try { conn.rollback(); } catch (SQLException rollback) { error.addSuppressed(rollback); }
            throw error;
        } finally { conn.setAutoCommit(true); }
    }

    public static long revenue(Connection conn, int producerId, int showId) throws SQLException {
        try (PreparedStatement query=conn.prepareStatement("SELECT COALESCE(SUM(c.total_centavos),0) "
                + "FROM compra_entrada c JOIN funcion_teatro f ON f.id=c.funcion_id WHERE f.id=? AND f.productora_id=?")) {
            query.setInt(1,showId); query.setInt(2,producerId);
            try (ResultSet row=query.executeQuery()) { row.next(); return row.getLong(1); }
        }
    }
}
