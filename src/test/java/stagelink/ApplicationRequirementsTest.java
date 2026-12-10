package stagelink;

import java.time.LocalDate;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ApplicationRequirementsTest {
    private Casting.Role role(String languages, String skills) {
        return new Casting.Role("role-1", "Principal", "", "", "", "", "", languages, skills);
    }

    private ActorProfile profile(String languages, String skills) {
        return new ActorProfile("", "", "", "", languages, skills, "", List.of());
    }

    private Casting.Role character(String gender) {
        return new Casting.Role("role-1", "Principal", "", "", gender, "", "", "", "");
    }

    private ActorProfile performer(String genders) {
        return new ActorProfile("", genders, "", "", "", "", "", List.of());
    }

    private HttpServletRequest request(Map<String, String[]> parameters) {
        return (HttpServletRequest) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {HttpServletRequest.class}, (proxy, method, args) -> {
                    String[] values = parameters.get(args == null ? null : args[0]);
                    return switch (method.getName()) {
                        case "getParameterValues" -> values;
                        case "getParameter" -> values == null || values.length == 0 ? null : values[0];
                        default -> throw new UnsupportedOperationException(method.getName());
                    };
                });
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

    @Test void expiredAuditionsRemainInFeedForSevenDaysWithoutAcceptingApplications() {
        for (int days = 1; days <= 7; days++) {
            Casting.Audition item = audition(Web.today().minusDays(days), true);
            assertTrue(item.visibleInFeed(), "Día " + days);
            assertTrue(item.expired());
            assertFalse(item.accepting());
            assertTrue(new Catalog.Entry(item, "").matches(request(Map.of()), Set.of()));
        }
    }

    @Test void eighthDayHidesFromFeedButPreservesSavedHistory() {
        Casting.Audition item = audition(Web.today().minusDays(8), true);
        Catalog.Entry entry = new Catalog.Entry(item, "");
        assertFalse(item.visibleInFeed());
        assertFalse(entry.matches(request(Map.of()), Set.of(item.id())));
        assertTrue(entry.matches(request(Map.of("saved", new String[] {"on"})), Set.of(item.id())));
        assertFalse(entry.matches(request(Map.of("saved", new String[] {"on"})), Set.of()));
        assertFalse(item.accepting());
    }

    @Test void currentFutureAndUndatedAuditionsRemainInFeed() {
        for (LocalDate deadline : new LocalDate[] {Web.today(), Web.today().plusDays(1), null}) {
            Casting.Audition item = audition(deadline, true);
            assertTrue(item.visibleInFeed());
            assertTrue(item.accepting());
            assertFalse(item.expired());
        }
    }

    @Test void manuallyClosedAuditionsRemainAccessibleInSavedList() {
        Casting.Audition item = audition(Web.today().plusDays(1), false);
        Catalog.Entry entry = new Catalog.Entry(item, "");
        assertFalse(item.visibleInFeed());
        assertFalse(item.accepting());
        assertFalse(item.expired());
        assertFalse(entry.visible(false, Set.of(item.id())));
        assertTrue(entry.visible(true, Set.of(item.id())));
    }

    @Test void expiredAuditionsStillRespectCatalogSearchAndFilters() {
        Catalog.Entry entry = new Catalog.Entry(audition(Web.today().minusDays(2), true), "Pequeña");
        assertTrue(entry.matches(request(Map.of("query", new String[] {"PRUEBA"},
                "type", new String[] {"teatro"}, "companySize", new String[] {"pequena"})), Set.of()));
        assertFalse(entry.matches(request(Map.of("query", new String[] {"Otra convocatoria"})), Set.of()));
        assertFalse(entry.matches(request(Map.of("type", new String[] {"Cine"})), Set.of()));
        assertFalse(entry.matches(request(Map.of("compensation", new String[] {"paid"})), Set.of()));
    }

    @Test void rejectsCharacterOutsideDeclaredInterpretationOptions() {
        assertEquals(List.of("Personaje a interpretar: Femenino (en tu perfil seleccionaste: Masculino)"),
                ApplicationRequirements.missing(character("Femenino"), performer("Masculino")));
        assertFalse(ApplicationRequirements.missing(character("Masculino"), performer("Femenino")).isEmpty());
    }

    @Test void eachCharacterCategoryAcceptsItsDeclaredInterpretation() {
        for (String category : ActorProfile.CASTING_GENDERS) {
            assertTrue(ApplicationRequirements.missing(character(category), performer(category)).isEmpty(), category);
        }
    }

    @Test void multipleInterpretationsAllowEachSelectedCategoryOnly() {
        ActorProfile artist = performer("Femenino, Masculino");
        assertTrue(ApplicationRequirements.missing(character("Femenino"), artist).isEmpty());
        assertTrue(ApplicationRequirements.missing(character("Masculino"), artist).isEmpty());
        assertFalse(ApplicationRequirements.missing(character("No binario"), artist).isEmpty());
    }

    @Test void anyOrUnspecifiedCharacterGenderDoesNotRestrictInterpretation() {
        for (String category : new String[] {null, "", "  ", "Cualquier género", " CUALQUIER   GENERO "}) {
            assertTrue(ApplicationRequirements.missing(character(category), ActorProfile.empty()).isEmpty());
            assertTrue(ApplicationRequirements.missing(character(category), performer("Masculino")).isEmpty());
        }
    }

    @Test void undeclaredInterpretationExplainsHowToCompleteProfile() {
        assertEquals(List.of("Personaje a interpretar: Femenino (selecciona tus opciones de interpretación en el perfil)"),
                ApplicationRequirements.missing(character("Femenino"), ActorProfile.empty()));
    }

    @Test void characterMatchingNormalizesCaseAndWhitespaceWithoutPartialMatches() {
        assertTrue(ApplicationRequirements.missing(character(" NO   BINARIO "), performer("No binario")).isEmpty());
        assertFalse(ApplicationRequirements.missing(character("Femenino"), performer("Femenino secundario")).isEmpty());
    }

    @Test void characterCompatibilityDoesNotSkipLanguagesOrSkills() {
        Casting.Role role = new Casting.Role("r", "Principal", "", "", "Femenino", "", "", "Inglés", "Canto");
        List<String> missing = ApplicationRequirements.missing(role, performer("Masculino"));
        assertEquals(3, missing.size());
        assertEquals("Idioma: Inglés", missing.get(1));
        assertEquals("Habilidad: Canto", missing.get(2));
    }

    @Test void previousSingleInterpretationProfilesKeepTheirOtherData() {
        ActorProfile saved = ActorProfile.read("{\"birthdate\":\"2000-01-01\",\"gender\":\"Masculino\","
                + "\"languages\":\"Español\",\"skills\":\"Canto\"}");
        assertEquals(List.of("Masculino"), saved.castingGenders());
        assertEquals("2000-01-01", saved.birthdate());
        assertEquals("Canto", saved.skills());
    }

    @Test void profileSaveAndReloadRetainsMultipleInterpretationsAndOtherFields() {
        ActorProfile previous = new ActorProfile("2000-01-01", "Masculino", "170 cm", "18–28", "Español", "Canto", "", List.of());
        ActorProfile saved = ActorProfile.fromRequest(request(Map.of(
                "castingGendersPresent", new String[] {"1"}, "gender", new String[] {"Femenino", "Masculino"})), previous);
        ActorProfile reloaded = ActorProfile.read(Casting.JSON.toJson(saved));
        assertEquals(List.of("Femenino", "Masculino"), reloaded.castingGenders());
        assertEquals(previous.birthdate(), reloaded.birthdate());
        assertEquals(previous.height(), reloaded.height());
        assertEquals(previous.skills(), reloaded.skills());
    }

    @Test void uncheckingAllInterpretationsClearsPreviousSelection() {
        ActorProfile saved = ActorProfile.fromRequest(request(Map.of("castingGendersPresent", new String[] {"1"})),
                performer("Masculino"));
        assertTrue(saved.castingGenders().isEmpty());
        assertFalse(ApplicationRequirements.missing(character("Masculino"), saved).isEmpty());
    }

    @Test void olderOrPartialProfileFormPreservesInterpretationWhenNotSubmitted() {
        ActorProfile saved = ActorProfile.fromRequest(request(Map.of("skills", new String[] {"Danza"})),
                performer("Masculino"));
        assertEquals(List.of("Masculino"), saved.castingGenders());
        assertEquals("Danza", saved.skills());
        assertEquals(List.of("Femenino"), ActorProfile.fromRequest(
                request(Map.of("gender", new String[] {"Femenino"})), saved).castingGenders());
    }

    @Test void profileDoesNotAcceptInventedInterpretationCategories() {
        assertThrows(IllegalArgumentException.class, () -> ActorProfile.fromRequest(request(Map.of(
                "castingGendersPresent", new String[] {"1"}, "gender", new String[] {"Cualquier género"})),
                performer("Masculino")));
    }
}
