package stagelink;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public final class ApplicationRequirements {
    private ApplicationRequirements() {}

    public static List<String> names(String value) {
        if (value == null || value.isBlank()) return List.of();
        LinkedHashMap<String, String> result = new LinkedHashMap<>();
        for (String part : value.split("[,;\\r\\n]+")) {
            String name = part.replaceAll("(?U)\\s+", " ").strip();
            if (!name.isEmpty()) result.putIfAbsent(key(name), name);
        }
        return List.copyOf(result.values());
    }

    public static String normalize(String value) {
        if (value != null && value.length() > 500) {
            throw new IllegalArgumentException("Cada lista de requisitos obligatorios admite hasta 500 caracteres.");
        }
        List<String> terms = names(value);
        if (terms.size() > 20 || terms.stream().anyMatch(item -> item.length() > 80)) {
            throw new IllegalArgumentException("Agrega hasta 20 requisitos por lista, de hasta 80 caracteres cada uno.");
        }
        return String.join(", ", terms);
    }

    public static List<String> missing(Casting.Role role, ActorProfile profile) {
        List<String> result = new ArrayList<>();
        String characterGender = role.gender() == null ? "" : role.gender().replaceAll("(?U)\\s+", " ").strip();
        if (!characterGender.isEmpty() && !key(characterGender).equals("cualquier genero")
                && profile.castingGenders().stream().noneMatch(value -> key(value).equals(key(characterGender)))) {
            String detail = profile.castingGenders().isEmpty()
                    ? "selecciona tus opciones de interpretación en el perfil"
                    : "en tu perfil seleccionaste: " + String.join(", ", profile.castingGenders());
            result.add("Personaje a interpretar: " + characterGender + " (" + detail + ")");
        }
        collectMissing(result, "Idioma: ", role.requiredLanguages(), profile.languages());
        collectMissing(result, "Habilidad: ", role.requiredSkills(), profile.skills());
        return List.copyOf(result);
    }

    private static void collectMissing(List<String> result, String label, String required, String available) {
        Set<String> known = names(available).stream().map(ApplicationRequirements::key).collect(Collectors.toSet());
        for (String name : names(required)) {
            if (!known.contains(key(name))) result.add(label + name);
        }
    }

    private static String key(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT);
    }
}
