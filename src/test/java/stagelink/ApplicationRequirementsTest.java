package stagelink;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ApplicationRequirementsTest {
    private Casting.Role role(String languages, String skills) {
        return new Casting.Role("role-1", "Principal", "", "", "", "", "", languages, skills);
    }

    private ActorProfile profile(String languages, String skills) {
        return new ActorProfile("", "", "", "", languages, skills, "", List.of());
    }

    private Casting.Audition audition(LocalDate deadline, boolean published) {
        return new Casting.Audition(1, 2, "Prueba", "Compañía", "Teatro", "", "ad-honorem", "", "", "", "",
                deadline == null ? null : deadline.toString(), Web.today().plusDays(10).toString(), "17:00",
                published, List.of(), List.of(), true);
    }

    @Test void acceptsAllRequiredLanguagesAndSkillsIgnoringCaseAndAccents() {
        assertEquals(List.of(), ApplicationRequirements.missing(role("Español, Inglés", "Actuación, Canto"),
                profile(" INGLES ; ESPANOL ", "Danza, actuacion, CANTO")));
    }

    @Test void reportsEachMissingRequirementAndKeepsMatchingOnes() {
        assertEquals(List.of("Idioma: Inglés", "Habilidad: Canto"),
                ApplicationRequirements.missing(role("Español, Inglés", "Actuación, Canto"),
                        profile("Español", "Actuación")));
    }

    @Test void doesNotTreatPartialWordsAsSkillsOrLanguages() {
        assertEquals(List.of("Idioma: Inglés", "Habilidad: Canto"),
                ApplicationRequirements.missing(role("Inglés", "Canto"),
                        profile("Inglés básico", "Encanto, canto lírico")));
    }

    @Test void emptyProfileCannotMeetMandatoryRequirements() {
        assertEquals(List.of("Idioma: Inglés", "Habilidad: Danza"),
                ApplicationRequirements.missing(role("Inglés", "Danza"), ActorProfile.empty()));
    }

    @Test void unconfiguredRequirementsAllowIncompleteLegacyProfiles() {
        assertEquals(List.of(), ApplicationRequirements.missing(role(null, null), ActorProfile.empty()));
        assertEquals(List.of(), ApplicationRequirements.missing(role("", ""), ActorProfile.empty()));
    }

    @Test void legacyRoleJsonRemainsCompatibleAndDoesNotInferRulesFromDescriptions() {
        String old = "[{\"id\":\"old\",\"name\":\"Principal\",\"description\":\"Canto e inglés\"}]";
        String normalized = Casting.normalizeRoles(old);
        Casting.Role saved = Casting.JSON.fromJson(normalized, Casting.Role[].class)[0];
        assertEquals("old", saved.id());
        assertEquals("Canto e inglés", saved.description());
        assertEquals("", saved.requiredLanguages());
        assertEquals("", saved.requiredSkills());
        assertTrue(ApplicationRequirements.missing(saved, ActorProfile.empty()).isEmpty());
    }

    @Test void normalizesDuplicatesWhitespaceAndSeparators() {
        assertEquals("Inglés, Español", ApplicationRequirements.normalize(" Inglés; INGLES, \nEspañol, espanol , "));
        assertEquals(List.of("Canto clásico"), ApplicationRequirements.names(" Canto\tclásico; canto clásico"));
    }

    @Test void rejectsOversizedOrExcessiveMandatoryLists() {
        assertThrows(IllegalArgumentException.class, () -> ApplicationRequirements.normalize("a".repeat(501)));
        assertThrows(IllegalArgumentException.class, () -> ApplicationRequirements.normalize("a".repeat(81)));
        String many = java.util.stream.IntStream.range(0, 21).mapToObj(i -> "Idioma " + i)
                .collect(java.util.stream.Collectors.joining(","));
        assertThrows(IllegalArgumentException.class, () -> ApplicationRequirements.normalize(many));
    }

    @Test void requiredListsArePreservedAndNormalizedWhenSavingRoles() {
        String json = Casting.JSON.toJson(List.of(role(" Inglés;INGLES ", " Canto, Danza ")));
        Casting.Role saved = Casting.JSON.fromJson(Casting.normalizeRoles(json), Casting.Role[].class)[0];
        assertEquals("Inglés", saved.requiredLanguages());
        assertEquals("Canto, Danza", saved.requiredSkills());
    }

    @Test void deadlineTodayStillAcceptsApplications() {
        assertTrue(audition(Web.today(), true).accepting());
        assertEquals("", audition(Web.today(), true).applicationBlockReason());
    }

    @Test void pastDeadlineRejectsEvenWhenAuditionItselfIsInTheFuture() {
        Casting.Audition item = audition(Web.today().minusDays(1), true);
        assertFalse(item.accepting());
        assertEquals("El plazo para postularse a esta convocatoria terminó.", item.applicationBlockReason());
    }

    @Test void closingAndExpirationHaveDistinctReasons() {
        assertEquals("Esta convocatoria está cerrada y no recibe postulaciones.",
                audition(Web.today().plusDays(2), false).applicationBlockReason());
        assertTrue(audition(null, true).accepting());
        assertFalse(audition(null, false).accepting());
    }
}
