<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="stagelink.Casting" %>
<%@ page import="stagelink.Database" %>
<%@ page import="stagelink.Web" %>
<%@ page import="java.sql.*"%>
<%
    java.util.List<Casting.Application> actorApplications = java.util.List.of();
    String actorError = "";
    if (!Web.producer(session)) {
        try (Connection conn = Database.open()) { actorApplications = Casting.applications(conn,Web.userId(session)); }
        catch (SQLException error) { application.log("No se pudieron leer las postulaciones del artista.",error); actorError = "No se pudieron cargar tus postulaciones. Intenta de nuevo."; }
    }
%>
<!doctype html>
<html lang="es">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="description"
	content="Da seguimiento a postulaciones o gestiona candidatos en StageLink Auditions.">
<title>Gestión · StageLink</title>

<!-- Icono vectorial SVG de la plataforma -->
<link rel="icon" type="image/svg+xml"
	href="data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 64 64'%3E%3Crect width='64' height='64' rx='16' fill='%230a0a0a'/%3E%3Cpath d='M18 18h30v8H27v7h17v8H27v10h-9z' fill='white'/%3E%3C/svg%3E">

<!-- Hoja de estilos general + estilos exclusivos de Productora (en ese orden) -->
<link rel="stylesheet" href="${pageContext.request.contextPath}/css/styles.css">
<link rel="stylesheet" href="${pageContext.request.contextPath}/css/producer.css">

<!-- Scripts: shell compartido, datos del servidor y lógica de la vista de Productora (en orden) -->
<%@ include file="WEB-INF/account-state.jspf" %>
<script src="${pageContext.request.contextPath}/javascript/app.js" defer></script>
<% if (Web.producer(session)) {
    try (Connection producerConn = Database.open()) { %>
<script type="application/json" id="producer-server-data"><%= Casting.JSON.toJson(Casting.producerState(producerConn, Web.userId(session))) %></script>
<%  } catch (SQLException error) {
        application.log("No se pudieron leer las convocatorias y postulaciones.", error); %>
<script type="application/json" id="producer-server-data">{"auditions":[],"candidates":[],"error":true}</script>
<%  }
} %>
<script src="${pageContext.request.contextPath}/javascript/producer-data.js" defer></script>
<script src="${pageContext.request.contextPath}/javascript/producer-dashboard.js" defer></script>
<script src="${pageContext.request.contextPath}/javascript/actor-dashboard.js" defer></script>
</head>
<body data-page="dashboard" <%= Web.shellAttributes(session) %>>
	<!-- Enlace de accesibilidad para saltar directamente al contenido -->
	<a class="skip-link" href="#main-content">Saltar al contenido</a>

	<div class="app-frame">
		<!-- Barra lateral de navegación compartida -->
		<aside class="sidebar" id="sidebar"></aside>

		<div class="main-column">
			<!-- Barra superior -->
			<header class="topbar" id="topbar"></header>

			<main class="content" id="main-content">

				<!-- ================================================================= -->
				<!-- 1. VISTA DEL DASHBOARD PARA EL ARTISTA (ACTOR) -->
				<!-- ================================================================= -->
				<section id="actor-dashboard" <%= Web.producer(session) ? "hidden" : "" %>>
					<div class="page-heading">
						<div>
							<h1>Mis postulaciones</h1>
							<p>Consulta el estado de cada proceso sin quedarte en una
								espera indefinida.</p>
						</div>
						<div class="heading-actions"><button class="button secondary" type="button" id="refresh-applications">Actualizar estado</button><a class="button" href="feed.jsp">Buscar audiciones</a></div>
					</div>

					<!-- Contenedor para las estadísticas de postulaciones del artista -->
					<p class="auth-message" data-type="error" id="actor-state-error" role="status" <%= actorError.isEmpty() ? "hidden" : "" %>><%= Web.html(actorError) %></p>
                    <div class="stats-grid" id="application-stats">
                    <div class="card stat-card"><strong><%= actorApplications.size() %></strong><span>Postulaciones</span></div>
                    <% for (String status : new String[]{"pending","shortlisted","accepted","rejected"}) { %>
                    <div class="card stat-card"><strong><%= actorApplications.stream().filter(item -> status.equals(item.status())).count() %></strong><span><%= Casting.APPLICATION_STATUS.get(status) %></span></div>
                    <% } %></div>

					<!-- Listado dinámico de postulaciones enviadas -->
					<div class="application-list" id="application-list">
<% if (!Web.producer(session)) {
        if (actorApplications.isEmpty() && actorError.isEmpty()) { %>
    <div class="empty-state card"><div class="empty-state-inner">
        <h2>Aún no tienes postulaciones</h2><p>Abre una convocatoria y elige un rol para postularte.</p>
    </div></div>
<%      }
        for (Casting.Application item : actorApplications) { %>
    <article class="card application-card">
        <div>
            <h3><%= Web.html(item.title()) %></h3>
            <p>Rol <%= Web.html(item.roleName()) %></p>
            <p>Enviada el <%= Web.html(item.appliedAt()) %></p>
            <span class="badge"><%= Web.html(Casting.APPLICATION_STATUS.getOrDefault(item.status(), item.status())) %></span>
        </div>
        <a class="button secondary small" href="audition.jsp?id=<%= item.auditionId() %>">Ver convocatoria</a>
    </article>
<%      }
} %>
                        </div>
				</section>

				<!-- ================================================================= -->
				<!-- 2. VISTA DEL DASHBOARD PARA LA PRODUCTORA (COMPAÑÍA) -->
				<!-- ================================================================= -->
				<section id="producer-dashboard" hidden>
					<div class="page-heading">
						<div>
							<h1>Gestión de talento</h1>
							<p>Revisa perfiles, califica candidatos y registra notas
								privadas en un solo lugar.</p>
						</div>
						<div class="form-actions" style="margin: 0">
							<button class="button secondary" id="refresh-candidates" type="button">Actualizar postulaciones</button>
							<a class="button secondary" href="my-shows.jsp">Mis obras y entradas</a>
							<a class="button" id="new-audition-link" href="create-audition.jsp">Nueva convocatoria</a>
						</div>
					</div>

					<!-- Aviso si la productora aún no tiene suscripción activa (lo gestiona producer-dashboard.js) -->
					<div class="auth-message" id="producer-sub-notice" data-type="info"
						style="margin-bottom: 20px" hidden></div>

					<p class="auth-message" id="audition-status-error" data-type="error" role="alert" hidden></p>
					<p class="form-note" id="producer-refresh-message" role="status" hidden></p>

				<div class="dashboard-grid">
						<!-- Columna izquierda: Listado de convocatorias creadas por la productora -->
                        <aside id="management-panel">
							<h2 class="section-title">Mis convocatorias</h2>
							<div class="management-list" id="management-list"></div>
						</aside>

						<!-- Columna derecha: Detalle de candidatos inscritos en la audición seleccionada -->
                        <section id="candidate-panel" tabindex="-1" aria-labelledby="candidate-panel-title" style="scroll-margin-top: 100px">
                            <h2 class="section-title" id="candidate-panel-title">Postulaciones recibidas</h2>
                            <a class="text-button" href="#management-panel">Volver a mis convocatorias</a>
							<label class="field" style="margin-bottom: 16px"> <span
								class="field-label">Candidatos de</span> <select class="select"
								id="managed-audition"></select>
							</label>

							<!-- Estadísticas de candidatos postulados -->
							<div class="stats-grid" id="candidate-stats"></div>

							<!-- Filtros por estado de postulación -->
							<div class="cand-filters" id="cand-filters"
								role="group" aria-label="Filtrar candidatos por estado"></div>

							<!-- Listado de perfiles de los aspirantes -->
							<div id="candidate-results" tabindex="-1" aria-labelledby="candidate-results-title" style="scroll-margin-top:100px">
                                <h3 class="section-title" id="candidate-results-title">Candidatos</h3>
                                <div class="candidate-list" id="candidate-list"></div>
                            </div>
						</section>
					</div>
				</section>

			</main>

			<!-- Barra de navegación inferior móvil -->
			<nav class="mobile-nav" id="mobile-nav"></nav>
		</div>
	</div>

	<!-- Diálogo: detalle del candidato (datos, materiales, calificación y nota privada) -->
	<dialog class="dialog" id="candidate-dialog"
		aria-labelledby="candidate-dialog-title">
		<header class="dialog-header">
			<div>
				<h2 id="candidate-dialog-title">Perfil del actor</h2>
				<p id="candidate-dialog-sub"></p>
			</div>
			<button class="dialog-close" type="button" data-close-dialog
				aria-label="Cerrar">
				<svg class="icon-inline" viewBox="0 0 24 24" fill="none"
					stroke="currentColor" stroke-width="1.8" aria-hidden="true">
          <path d="m6 6 12 12M18 6 6 18"></path>
        </svg>
			</button>
		</header>
		<div class="dialog-body" id="candidate-dialog-body"></div>
        <p class="auth-message" id="candidate-save-error" data-type="error" role="alert" hidden style="margin: 0 20px"></p>
		<footer class="dialog-actions">
			<button class="button secondary" type="button" data-close-dialog>Cerrar</button>
			<button class="button" type="button" id="candidate-save-note">Guardar
				nota y calificación</button>
		</footer>
	</dialog>
</body>
</html>
