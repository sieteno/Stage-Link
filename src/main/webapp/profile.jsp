<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.sql.*"%>
<%@ page import="stagelink.Database,stagelink.Web,stagelink.Casting,stagelink.ActorProfile" %>
<%
    String mensajeFeedback = "";
    String tipoMensaje = "";
    int userId = Web.userId(session);
    boolean esProductora = Web.producer(session);
    String nombre = "";
    String ciudad = "";
    String biografia = "";
    String telefono = "";
    ActorProfile actorProfile = ActorProfile.empty();
    Accounts.ProducerProfile producerProfile = Accounts.ProducerProfile.empty();
    boolean jsonRequest = "POST".equals(request.getMethod()) && request.getHeader("Accept") != null
            && request.getHeader("Accept").contains("application/json");
    try (Connection conn = Database.open()) {
        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT nombre, ciudad, biografia, telefono, perfil_actor_json, perfil_productora_json FROM usuario WHERE id = ?")) {
            stmt.setInt(1, userId);
            try (ResultSet user = stmt.executeQuery()) {
                if (!user.next()) throw new SQLException("No se encontró la cuenta del perfil.");
                nombre = user.getString("nombre");
                ciudad = user.getString("ciudad");
                biografia = user.getString("biografia");
                telefono = user.getString("telefono");
                actorProfile = ActorProfile.read(user.getString("perfil_actor_json"));
                producerProfile = Accounts.ProducerProfile.read(user.getString("perfil_productora_json"));
            }
        }
        if ("POST".equals(request.getMethod())) {
            String name = Web.field(request, "displayName");
            String city = Web.field(request, "city");
            String bio = Web.field(request, "bio");
            String phone = Web.field(request, "phone");
            nombre = name;
            ciudad = city;
            biografia = bio;
            telefono = phone;
            try {
                if (name.isEmpty() || name.length() > 80 || city.length() > 120 || phone.length() > 40
                        || bio.length() > 12_000) {
                    throw new IllegalArgumentException("Revisa el nombre y el tamaño de los datos del perfil.");
                }
                ActorProfile updated = esProductora ? actorProfile : ActorProfile.fromRequest(request, actorProfile);
                Accounts.ProducerProfile company = esProductora ? Accounts.ProducerProfile.fromRequest(request, producerProfile) : producerProfile;
                String sql = "UPDATE usuario SET nombre = ?, ciudad = ?, biografia = ?, telefono = ?, "
                        + "perfil_actor_json = ?, perfil_productora_json = ? WHERE id = ?";
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setString(1, name);
                    stmt.setString(2, city);
                    stmt.setString(3, bio);
                    stmt.setString(4, phone);
                    stmt.setString(5, Casting.JSON.toJson(updated));
                    stmt.setString(6, Casting.JSON.toJson(company));
                    stmt.setInt(7, userId);
                    stmt.executeUpdate();
                }
                actorProfile = updated;
                producerProfile = company;
                session.setAttribute("hasAvatar", !(esProductora ? company.avatar() : updated.avatar()).isEmpty());
                session.setAttribute("userName", name);
                mensajeFeedback = "Perfil actualizado.";
                tipoMensaje = "success";
            } catch (IllegalArgumentException error) {
                mensajeFeedback = error.getMessage();
                tipoMensaje = "error";
                response.setStatus(400);
            }
        }
    } catch (SQLException error) {
        application.log("Error en el perfil de StageLink.", error);
        mensajeFeedback = "El perfil no está disponible en este momento.";
        tipoMensaje = "error";
        response.setStatus(503);
    }
    if (jsonRequest) {
        response.setContentType("application/json; charset=UTF-8");
        out.print(Casting.JSON.toJson(java.util.Map.of("ok", "success".equals(tipoMensaje), "message", mensajeFeedback)));
        return;
    }
%>
<!doctype html>
<html lang="es">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="description"
	content="Edita tu perfil profesional de StageLink Auditions.">
<title>Mi perfil · StageLink</title>

<!-- Icono vectorial SVG de la plataforma -->
<link rel="icon" type="image/svg+xml"
	href="data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 64 64'%3E%3Crect width='64' height='64' rx='16' fill='%230a0a0a'/%3E%3Cpath d='M18 18h30v8H27v7h17v8H27v10h-9z' fill='white'/%3E%3C/svg%3E">

<!-- Hoja de estilos general + estilos exclusivos de Productora (en ese orden) -->
<link rel="stylesheet" href="${pageContext.request.contextPath}/css/styles.css">
<link rel="stylesheet" href="${pageContext.request.contextPath}/css/producer.css">

<!-- Scripts: shell compartido, datos del servidor y lógica de perfil de Productora (en orden) -->
<%@ include file="WEB-INF/account-state.jspf" %>
<script src="${pageContext.request.contextPath}/javascript/app.js" defer></script>
<script src="${pageContext.request.contextPath}/javascript/producer-data.js" defer></script>
<script src="${pageContext.request.contextPath}/javascript/producer-profile.js" defer></script>
<% if (!esProductora) { %>
<script type="application/json" id="actor-profile-data"><%= Casting.JSON.toJson(actorProfile) %></script>
<script src="${pageContext.request.contextPath}/javascript/actor-profile.js" defer></script>
<% } %>
</head>
<body data-page="profile" <%= Web.shellAttributes(session) %>>
	<!-- Enlace de accesibilidad para saltar directamente al contenido principal -->
	<a class="skip-link" href="#main-content">Saltar al contenido</a>

	<div class="app-frame">
		<!-- Barra lateral de navegación compartida -->
		<aside class="sidebar" id="sidebar"></aside>

		<div class="main-column">
			<!-- Barra superior -->
			<header class="topbar" id="topbar"></header>

			<main class="content" id="main-content">
				<div class="page-heading">
					<div>
						<h1>Mi perfil</h1>
						<p>Mantén actualizados tus datos para postularte o publicar
							convocatorias con menos pasos.</p>
					</div>
				</div>

				<!-- Mensaje de feedback si se guardaron los cambios con éxito o ocurrió un error -->
				<% if (!mensajeFeedback.isEmpty()) { %>
				<div class="auth-message" data-type="<%= tipoMensaje %>"
					style="margin-bottom: 20px;">
					<%= Web.html(mensajeFeedback) %>
				</div>
				<% } %>

				<!-- Mensaje del guardado en el servidor de Productora (lo gestiona producer-profile.js) -->
				<div class="auth-message" id="profile-message" role="status"
					data-type="success" hidden style="margin-bottom: 20px;"></div>

				<div class="profile-layout">
					<!-- Columna izquierda: Panel de avatar y foto de perfil -->
					<aside class="card panel profile-card">
						<div class="profile-avatar-large" id="profile-avatar-preview"
							aria-live="polite"></div>
						<h2 id="profile-preview-name"><%= Web.html(nombre) %></h2>
						<p id="profile-preview-role"><%= esProductora ? "Productora" : "Artista escénico" %></p>
						<label class="button secondary" for="profile-avatar-input">Cambiar
							foto</label> <input class="file-input" id="profile-avatar-input"
							type="file" accept="image/png,image/jpeg,image/webp">
                        <p class="form-note">PNG, JPG o WebP de hasta 500 KB.</p>
                        <a class="text-button" href="reset-password.jsp">Cambiar contraseña</a>
					</aside>

					<!-- Columna derecha: Formulario completo de datos del perfil -->
					<form class="card panel" id="profile-form" action="profile.jsp"
						method="POST">
						<%= Web.csrfInput(session) %>
							<input type="hidden" name="avatar" value="<%= Web.html(esProductora ? producerProfile.avatar() : actorProfile.avatar()) %>">
                        <% if (!esProductora) { %>
							<input type="hidden" name="workHistoryJson" value="<%= Web.html(Casting.JSON.toJson(actorProfile.workHistory())) %>">
							<% } %>

						<!-- Tipo de cuenta (Informativo / Bloqueado) -->
						<section id="tipo-cuenta" aria-labelledby="role-section-title">
							<h2 class="section-title" id="role-section-title">Tipo de
								cuenta</h2>
							<p class="form-note">El tipo de cuenta se definió al
								registrarte y no puede cambiarse desde el perfil.</p>
							<div class="card" style="margin-top: 12px; padding: 18px"
								aria-live="polite">
								<strong id="account-type-label"><%= esProductora ? "Productora / compañía" : "Artista escénico" %></strong>
								<p class="form-note" id="account-type-description"
									style="margin-top: 4px"></p>
							</div>
						</section>

						<!-- Suscripción de la productora (la muestra y rellena producer-profile.js) -->
						<section id="subscription-section" style="margin-top: 28px"
							aria-labelledby="subscription-title" hidden>
							<h2 class="section-title" id="subscription-title">Suscripción</h2>
							<div class="card subscription-card" id="subscription-card"
								aria-live="polite"></div>
						</section>

						<!-- Información principal editable -->
						<section style="margin-top: 28px"
							aria-labelledby="profile-data-title">
							<h2 class="section-title" id="profile-data-title">Información
								principal</h2>
							<div class="form-grid">
								<label class="field"><span class="field-label">Nombre
										visible</span><input class="input" name="displayName" value="<%= Web.html(nombre) %>" maxlength="80" required
									autocomplete="name"></label> <label class="field"><span
									class="field-label">Ciudad</span><input class="input"
									name="city" value="<%= Web.html(ciudad) %>" maxlength="120" required autocomplete="address-level2"></label> <label
									class="field span-2"><span class="field-label">Biografía</span>
								<textarea class="textarea" name="bio" required><%= Web.html(biografia) %></textarea></label> <label
									class="field"><span class="field-label">Teléfono</span><input
									class="input" name="phone" value="<%= Web.html(telefono) %>" maxlength="40" autocomplete="tel"></label>
							</div>
						</section>

						<!-- Campos específicos para Artistas -->
						<section id="actor-fields" <%= esProductora ? "hidden" : "" %> style="margin-top: 28px"
							aria-labelledby="actor-data-title">
							<h2 class="section-title" id="actor-data-title">Información
								artística</h2>
							<div class="form-grid">
								<label class="field"><span class="field-label">Fecha
										de nacimiento</span><input class="input" type="date" name="birthdate" value="<%= Web.html(actorProfile.birthdate()) %>"></label>
								<fieldset class="fieldset field span-2" aria-describedby="casting-genders-hint">
									<legend>Géneros de personaje que puedes interpretar</legend>
									<input type="hidden" name="castingGendersPresent" value="1">
									<div class="check-grid" style="margin-top: 8px">
<% for (String option : ActorProfile.CASTING_GENDERS) { %>
										<label class="check-card"><input type="checkbox" name="gender" value="<%= Web.html(option) %>" <%= actorProfile.castingGenders().contains(option) ? "checked" : "" %>> <%= Web.html(option) %></label>
<% } %>
									</div>
									<p class="field-hint" id="casting-genders-hint" style="margin-top: 8px">Selecciona una o varias opciones de interpretación. Se comparan con el género del personaje del rol. Si no seleccionas ninguna, solo podrás postularte a roles sin restricción de género.</p>
								</fieldset>
								<label class="field"><span
									class="field-label">Estatura</span><input class="input"
									name="height" value="<%= Web.html(actorProfile.height()) %>" maxlength="40" placeholder="Ej. 165 cm"></label> <label
									class="field"><span class="field-label">Rango de
										representación</span><input class="input" name="ageRange"
									value="<%= Web.html(actorProfile.ageRange()) %>" maxlength="100" placeholder="Ej. 18–28 años"></label> <label class="field"><span
									class="field-label">Idiomas</span><input class="input"
									name="languages" value="<%= Web.html(actorProfile.languages()) %>" maxlength="500" placeholder="Ej. Español, inglés"><span class="field-hint">Sepáralos por comas. Se usan para comprobar los idiomas obligatorios de cada rol.</span></label> <label class="field span-2"><span
									class="field-label">Habilidades</span><input class="input"
									name="skills" value="<%= Web.html(actorProfile.skills()) %>" maxlength="2000" placeholder="Actuación, canto, danza…"><span class="field-hint">Sepáralas por comas. Registra tus habilidades para comprobar los requisitos obligatorios del rol.</span></label>
							</div>

							<!-- Historial de experiencia -->
							<div class="history-builder">
								<h3 class="section-title">Experiencia en producciones</h3>
								<p class="form-note">Registra obras, cortos o montajes que
									formen parte de tu hoja de vida.</p>
								<div class="form-grid" style="margin-top: 14px">
									<label class="field"><span class="field-label">Producción</span><input
										class="input" name="historyProduction"
										placeholder="Ej. La vida es sueño"></label> <label
										class="field"><span class="field-label">Compañía</span><input
										class="input" name="historyCompany"></label> <label
										class="field"><span class="field-label">Personaje
											o función</span><input class="input" name="historyRole"></label> <label
										class="field"><span class="field-label">Año</span><input
										class="input" type="number" name="historyYear" min="1900"
										max="2200" placeholder="2026"></label> <label
										class="field span-2"><span class="field-label">Descripción
											breve</span><input class="input" name="historyDescription"
										placeholder="Participación, director o reconocimiento"></label>
								</div>
								<button class="button secondary small" id="add-work-history"
									type="button" style="margin-top: 12px">Agregar
									experiencia</button>
								<div class="management-list" id="work-history-list"
									style="margin-top: 14px"></div>
							</div>
						</section>

						<!-- Campos específicos para Productoras (ocultos por defecto según el rol) -->
						<section id="producer-fields" style="margin-top: 28px"
							aria-labelledby="producer-data-title" hidden>
							<h2 class="section-title" id="producer-data-title">Información
								de la compañía</h2>

							<!-- Estado de aprobación de la cuenta (Fase 2, sección 1.4-D) -->
							<div id="company-approval" style="margin-bottom: 16px"></div>

							<div class="form-grid">
								<label class="field"><span class="field-label">Tipo
										de compañía</span><input class="input" name="companyType" value="<%= Web.html(producerProfile.companyType()) %>"></label> <label
									class="field"><span class="field-label">Tamaño
										de la compañía</span><select class="select" name="companySize"><option
											value="">Sin especificar</option>
										<option <%= "Independiente".equals(producerProfile.companySize()) ? "selected" : "" %>>Independiente</option>
										<option <%= "Pequeña".equals(producerProfile.companySize()) ? "selected" : "" %>>Pequeña</option>
										<option <%= "Mediana".equals(producerProfile.companySize()) ? "selected" : "" %>>Mediana</option>
										<option <%= "Grande".equals(producerProfile.companySize()) ? "selected" : "" %>>Grande</option></select></label> <label class="field"><span
									class="field-label">Persona de contacto</span><input
									class="input" name="contactName" value="<%= Web.html(producerProfile.contactName()) %>"></label> <label class="field"><span
									class="field-label">Correo de contacto</span><input
									class="input" type="email" name="contactEmail" value="<%= Web.html(producerProfile.contactEmail()) %>"
									autocomplete="email"></label> <label class="field span-2"><span
									class="field-label">Sitio web</span><input class="input"
									type="url" name="website" value="<%= Web.html(producerProfile.website()) %>" placeholder="https://"></label>
							</div>
						</section>

						<!-- Botones de acción del formulario -->
						<div class="form-actions">

							<button class="button" type="submit">Guardar cambios</button>
						</div>
					</form>
				</div>
			</main>

			<!-- Barra de navegación inferior móvil -->
			<nav class="mobile-nav" id="mobile-nav"></nav>
		</div>
	</div>
</body>
</html>
