<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="stagelink.Database,stagelink.Catalog,stagelink.Casting,stagelink.Web,java.sql.*,java.util.*" %>
<%
    List<Catalog.Entry> entries = List.of();
    List<Catalog.Entry> results = new ArrayList<>();
    Set<Integer> saved = Set.of();
    Set<String> roles = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    Set<String> locations = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    Set<String> types = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    String feedError = "";
    boolean onlySaved = request.getParameter("saved") != null;
    boolean emptySearch = "1".equals(Web.field(request,"search")) && !onlySaved;
    for (String filter : new String[]{"query","type","compensation","role","location","companySize"}) {
        if (!Web.field(request,filter).isBlank()) emptySearch = false;
    }
    try (Connection conn = Database.open()) {
        entries = Catalog.list(conn,Web.userId(session));
        saved = Catalog.saved(conn,Web.userId(session));
        for (Catalog.Entry entry : entries) {
            if (entry.matches(request,saved)) results.add(entry);
            if (entry.visible(onlySaved,saved)) {
                types.add(entry.audition().type());
                for (Casting.Role role : entry.audition().roles()) roles.add(role.name());
                if (entry.location() != null && !entry.location().isBlank()) locations.add(entry.location());
            }
        }
    } catch (SQLException error) {
        application.log("No se pudo cargar el catálogo.",error);
        feedError = "No se pudieron cargar las convocatorias. Intenta de nuevo.";
        response.setStatus(503);
    }
    String returnTo = "feed.jsp" + (request.getQueryString() == null ? "" : "?" + request.getQueryString());
%>
<!doctype html><html lang="es"><head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>Audiciones · StageLink</title><link rel="stylesheet" href="css/styles.css"><script src="javascript/app.js" defer></script>
</head><body data-page="feed" <%= Web.shellAttributes(session) %>>
<a class="skip-link" href="#main-content">Saltar al contenido</a>
<div class="app-frame"><aside class="sidebar" id="sidebar"></aside><div class="main-column">
<header class="topbar" id="topbar"></header><main class="content" id="main-content">
<div class="page-heading"><div><h1><%= onlySaved ? "Convocatorias guardadas" : "Convocatorias de audición" %></h1><p>Busca por obra, compañía, rol o ubicación.</p>
<% if (!onlySaved) { %><p class="form-note">Las convocatorias vencidas permanecen visibles hasta siete días después de su fecha límite.</p><% } %></div>
<a class="button secondary" id="feed-primary-action" href="<%= Web.producer(session) ? "create-audition.jsp" : Web.userId(session) > 0 ? "portfolio.jsp" : "auth.jsp" %>"><%= Web.producer(session) ? "Publicar convocatoria" : Web.userId(session) > 0 ? "Mi portafolio" : "Iniciar sesión" %></a></div>
<% if (emptySearch && feedError.isEmpty()) { %><p class="auth-message" id="filter-message" role="status" data-type="info">No seleccionaste ningún filtro. Selecciona al menos uno o escribe qué quieres buscar.</p><% } %>
<form class="filters" id="filter-form" role="search" action="feed.jsp" method="GET">
<label class="field"><span class="sr-only">Buscar por obra, compañía, rol o ubicación</span><input class="input" type="search" name="query" placeholder="Obra, compañía, rol…" value="<%= Web.html(request.getParameter("query")) %>"></label>
<label class="field"><span class="sr-only">Tipo de proyecto</span><select class="select" name="type"><option value="">Todo tipo</option>
<% for (String value : types) { %><option <%= value.equals(request.getParameter("type")) ? "selected" : "" %>><%= Web.html(value) %></option><% } %></select></label>
<label class="field"><span class="sr-only">Compensación</span><select class="select" name="compensation"><option value="">Toda compensación</option>
<% for (String[] option : new String[][]{{"paid","Remunerado"},{"ad-honorem","Ad honorem"},{"experience","Intercambio"}}) { %>
<option value="<%= option[0] %>" <%= option[0].equals(request.getParameter("compensation")) ? "selected" : "" %>><%= option[1] %></option><% } %></select></label>
<label class="field"><span class="sr-only">Rol</span><select class="select" name="role"><option value="">Todo rol</option>
<% for (String value : roles) { %><option <%= value.equals(request.getParameter("role")) ? "selected" : "" %>><%= Web.html(value) %></option><% } %></select></label>
<label class="field"><span class="sr-only">Ubicación</span><select class="select" name="location"><option value="">Toda ubicación</option>
<% for (String value : locations) { %><option <%= value.equals(request.getParameter("location")) ? "selected" : "" %>><%= Web.html(value) %></option><% } %></select></label>
<label class="field"><span class="sr-only">Tamaño de la compañía</span><select class="select" name="companySize"><option value="">Toda compañía</option>
<% for (String value : new String[]{"Independiente","Pequeña","Mediana","Grande"}) { %><option <%= value.equals(request.getParameter("companySize")) ? "selected" : "" %>><%= value %></option><% } %></select></label>
<label class="filter-toggle"><input type="checkbox" name="saved" <%= onlySaved ? "checked" : "" %>>Solo guardadas</label>
<button class="button ghost small" type="submit" name="search" value="1">Buscar</button></form>
<div class="page-heading"><p class="results-meta" id="results-count" aria-live="polite"><%= results.size() %> <%= results.size() == 1 ? "convocatoria" : "convocatorias" %></p>
<a class="button ghost small" id="clear-filters" href="feed.jsp">Limpiar filtros</a></div>
<% if (!feedError.isEmpty()) { %><p class="auth-message" role="alert" data-type="error"><%= Web.html(feedError) %></p><% } %>
<% if (onlySaved && Web.userId(session) == 0) { %><p>Inicia sesión para guardar convocatorias y consultar tu lista.</p><a class="button" href="auth.jsp">Iniciar sesión</a><% } %>
<section class="audition-grid" id="audition-results" aria-label="Resultados de audiciones">
<% for (Catalog.Entry entry : results) { Casting.Audition item = entry.audition(); boolean isSaved = saved.contains(item.id()); %>
<article class="card panel audition-card" data-audition-id="<%= item.id() %>">
<span class="badge"><%= Web.html(item.type()) %></span><span class="badge"><%= item.expired() ? "Vencida" : item.accepting() ? "Abierta" : "Cerrada" %></span>
<h2><a href="audition.jsp?id=<%= item.id() %>"><%= Web.html(item.title()) %></a></h2>
<p><%= Web.html(item.company()) %></p><p><%= Web.html(item.description().length() > 240 ? item.description().substring(0,240) + "…" : item.description()) %></p>
<p class="form-note"><%= Web.html(entry.location()) %> · <%= Web.html(item.compensation()) %></p>
<div class="form-actions"><a class="button secondary small" href="audition.jsp?id=<%= item.id() %>">Ver detalles</a>
<% if (Web.userId(session) > 0) { %>
<form action="saved-audition.jsp" method="POST">
<%= Web.csrfInput(session) %><input type="hidden" name="id" value="<%= item.id() %>"><input type="hidden" name="action" value="<%= isSaved ? "remove" : "save" %>"><input type="hidden" name="returnTo" value="<%= Web.html(returnTo) %>">
<button class="text-button" type="submit" aria-pressed="<%= isSaved %>"><%= isSaved ? "Quitar de guardadas" : "Guardar convocatoria" %></button></form>
<% } %></div></article>
<% } if (results.isEmpty() && feedError.isEmpty() && !emptySearch) { %><div class="empty-state card panel"><p>No se encontraron convocatorias con estos filtros.</p></div><% } %>
</section></main><nav class="mobile-nav" id="mobile-nav"></nav></div></div>
</body></html>
