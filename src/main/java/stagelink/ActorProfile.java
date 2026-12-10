package stagelink;

import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import javax.servlet.http.HttpServletRequest;

public record ActorProfile(String birthdate, String gender, String height, String ageRange,
                           String languages, String skills, String avatar, List<Experience> workHistory) {
    public static final List<String> CASTING_GENDERS = List.of("Femenino", "Masculino", "No binario");
    public record Experience(String production, String company, String role, String year, String description) {}

    public static ActorProfile empty() {
        return new ActorProfile("", "", "", "", "", "", "", List.of());
    }

    public static ActorProfile read(String json) {
        if (json == null || json.isBlank()) return empty();
        try {
            ActorProfile profile = Casting.JSON.fromJson(json, ActorProfile.class);
            return profile == null ? empty() : profile.checked();
        } catch (com.google.gson.JsonParseException | IllegalArgumentException error) {
            return empty();
        }
    }

    public static ActorProfile fromRequest(HttpServletRequest request, ActorProfile previous) {
        List<Experience> history = previous.workHistory();
        if (request.getParameter("workHistoryJson") != null) {
            try {
                Experience[] incoming = Casting.JSON.fromJson(request.getParameter("workHistoryJson"), Experience[].class);
                if (incoming == null) throw new IllegalArgumentException();
                history = Arrays.asList(incoming);
            } catch (RuntimeException error) {
                throw new IllegalArgumentException("Revisa la lista de experiencia profesional.");
            }
        }
        return new ActorProfile(field(request, "birthdate", previous.birthdate()),
                castingGenderField(request, previous.gender()), field(request, "height", previous.height()),
                field(request, "ageRange", previous.ageRange()), field(request, "languages", previous.languages()),
                field(request, "skills", previous.skills()), field(request, "avatar", previous.avatar()), history).checked();
    }

    public Integer age() {
        return birthdate.isEmpty() ? null : Period.between(LocalDate.parse(birthdate), Web.today()).getYears();
    }

    public List<String> skillList() {
        return Arrays.stream(skills.split(",")).map(String::trim).filter(value -> !value.isEmpty()).toList();
    }

    public List<String> castingGenders() {
        return ApplicationRequirements.names(gender);
    }

    private ActorProfile checked() {
        String date = bounded(birthdate, 10);
        if (!date.isEmpty()) {
            try {
                LocalDate parsed = LocalDate.parse(date);
                if (parsed.isAfter(Web.today()) || parsed.isBefore(LocalDate.of(1900, 1, 1))) {
                    throw new IllegalArgumentException("Revisa la fecha de nacimiento.");
                }
            } catch (DateTimeParseException error) {
                throw new IllegalArgumentException("Revisa la fecha de nacimiento.");
            }
        }
        List<String> castingGenders = ApplicationRequirements.names(bounded(gender, 40));
        if (!CASTING_GENDERS.containsAll(castingGenders)) {
            throw new IllegalArgumentException("Selecciona opciones válidas de interpretación del personaje.");
        }
        String cleanGender = String.join(", ", castingGenders);
        List<Experience> history = new ArrayList<>();
        if (workHistory != null) {
            if (workHistory.size() > 100) {
                throw new IllegalArgumentException("Puedes registrar hasta 100 experiencias.");
            }
            for (Experience item : workHistory) {
                if (item == null || item.production() == null || item.production().isBlank()) {
                    throw new IllegalArgumentException("Cada experiencia necesita el nombre de la producción.");
                }
                String year = bounded(item.year(), 4);
                if (!year.isEmpty() && (!year.matches("[0-9]{4}") || Integer.parseInt(year) < 1900
                        || Integer.parseInt(year) > 2200)) {
                    throw new IllegalArgumentException("Revisa el año de la experiencia profesional.");
                }
                history.add(new Experience(bounded(item.production(), 160), bounded(item.company(), 160),
                        bounded(item.role(), 160), year, bounded(item.description(), 2000)));
            }
        }
        return new ActorProfile(date, cleanGender, bounded(height, 40), bounded(ageRange, 100),
                bounded(languages, 500), bounded(skills, 2000), checkedAvatar(avatar), List.copyOf(history));
    }

    private static String field(HttpServletRequest request, String name, String previous) {
        return request.getParameter(name) == null ? previous : Web.field(request, name);
    }

    private static String castingGenderField(HttpServletRequest request, String previous) {
        if (request.getParameter("castingGendersPresent") == null) return field(request, "gender", previous);
        String[] selected = request.getParameterValues("gender");
        return selected == null ? "" : String.join(", ", selected);
    }

    private static String bounded(String value, int max) {
        String clean = value == null ? "" : value.trim();
        if (clean.length() > max) throw new IllegalArgumentException("Un dato del perfil supera el tamaño permitido.");
        return clean;
    }

    static String checkedAvatar(String value) {
        String data = bounded(value, 700_000);
        if (data.isEmpty()) return "";
        if (!data.matches("data:image/(png|jpeg|webp);base64,[A-Za-z0-9+/=]+")) {
            throw new IllegalArgumentException("La foto debe ser una imagen PNG, JPG o WebP.");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(data.substring(data.indexOf(',') + 1));
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("No se pudo leer la foto.");
        }
        if (bytes.length > 512_000) throw new IllegalArgumentException("La foto debe pesar como máximo 500 KB.");
        boolean png = bytes.length >= 8 && (bytes[0] & 255) == 137 && bytes[1] == 80 && bytes[2] == 78
                && bytes[3] == 71 && bytes[4] == 13 && bytes[5] == 10 && bytes[6] == 26 && bytes[7] == 10;
        boolean jpeg = bytes.length >= 3 && (bytes[0] & 255) == 255 && (bytes[1] & 255) == 216 && (bytes[2] & 255) == 255;
        boolean webp = bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
        if (!(data.startsWith("data:image/png;") && png || data.startsWith("data:image/jpeg;") && jpeg
                || data.startsWith("data:image/webp;") && webp)) {
            throw new IllegalArgumentException("La foto no corresponde al formato indicado.");
        }
        return data;
    }
}
