package stagelink;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.*;
import javax.servlet.http.HttpSession;

public final class TicketSession {
    public record Viewer(String sessionHash, int userId, boolean producer, Set<Long> recovered) {}
    public record Intent(String id, Ticketing.Quote quote, long expiresAt) {}
    private static final SecureRandom RANDOM = new SecureRandom();
    private TicketSession() {}

    public static Viewer viewer(HttpSession session) {
        synchronized (session) {
            String secret = (String) session.getAttribute("ticketGuestKey");
            if (secret == null) {
                byte[] bytes = new byte[32]; RANDOM.nextBytes(bytes);
                secret = HexFormat.of().formatHex(bytes);
                session.setAttribute("ticketGuestKey",secret);
            }
            Set<Long> recovered = recovered(session);
            return new Viewer(hash(secret),Web.userId(session),Web.producer(session),Set.copyOf(recovered));
        }
    }
    @SuppressWarnings("unchecked")
    private static Set<Long> recovered(HttpSession session) {
        Object existing = session.getAttribute("ticketRecovered");
        if (existing instanceof Set<?>) return (Set<Long>) existing;
        Set<Long> ids = new LinkedHashSet<>();
        session.setAttribute("ticketRecovered",ids);
        return ids;
    }
    public static void grant(HttpSession session, long id) {
        synchronized (session) {
            Set<Long> ids = recovered(session);
            ids.add(id);
            while (ids.size()>100) ids.remove(ids.iterator().next());
        }
    }
    @SuppressWarnings("unchecked")
    private static Map<String,Intent> intents(HttpSession session) {
        Object existing = session.getAttribute("ticketIntents");
        if (existing instanceof Map<?,?>) return (Map<String,Intent>) existing;
        Map<String,Intent> values = new LinkedHashMap<>();
        session.setAttribute("ticketIntents",values);
        return values;
    }
    public static Intent issue(HttpSession session, Ticketing.Quote quote) {
        synchronized (session) {
            Map<String,Intent> values = intents(session);
            Intent result = new Intent(UUID.randomUUID().toString(),quote,System.currentTimeMillis()+15*60*1000);
            values.put(result.id(),result);
            while (values.size()>30) values.remove(values.keySet().iterator().next());
            return result;
        }
    }
    public static Intent intent(HttpSession session, String id) {
        synchronized (session) {
            Intent value = intents(session).get(id);
            if (value == null || value.expiresAt()<System.currentTimeMillis()) {
                throw new IllegalArgumentException("La selección venció. Vuelve a elegir tus entradas en la cartelera.");
            }
            return value;
        }
    }
    public static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException error) { throw new IllegalStateException(error); }
    }
    public static String code(String prefix) {
        byte[] bytes = new byte[12]; RANDOM.nextBytes(bytes);
        return prefix + HexFormat.of().withUpperCase().formatHex(bytes);
    }
}
