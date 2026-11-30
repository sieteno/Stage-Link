<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="stagelink.Database,stagelink.Web,stagelink.Portfolio,java.sql.*,java.util.*" %>
<%
    if ("POST".equals(request.getMethod())) { request.getRequestDispatcher("/portfolio-action").forward(request,response); return; }
    List<Portfolio.Item> materials = List.of();
    String portfolioError = "";
    try (Connection conn = Database.open()) { materials = Portfolio.list(conn,Web.userId(session)); }
    catch (SQLException error) { application.log("No se pudo cargar el portafolio.",error); portfolioError = "No se pudo cargar tu portafolio. Intenta de nuevo."; response.setStatus(503); }
%>
<!doctype html><html lang="es"><head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>Portafolio · StageLink</title><link rel="stylesheet" href="css/styles.css">
<script src="javascript/app.js" defer></script><script src="javascript/portfolio.js" defer></script>
</head><body data-page="portfolio" <%= Web.shellAttributes(session) %>>
<a class="skip-link" href="#main-content">Saltar al contenido</a>
<div class="app-frame"><aside class="sidebar" id="sidebar"></aside><div class="main-column">
<header class="topbar" id="topbar"></header><main class="content" id="main-content">
<div class="page-heading"><div><h1>Mi portafolio</h1><p>Agrega archivos o enlaces y elígelos al postularte.</p></div>
<p class="results-meta" id="material-count"><%= materials.size() %> materiales</p></div>
<p class="auth-message" id="portfolio-message" role="status" hidden></p>
<% if (!portfolioError.isEmpty()) { %><p class="auth-message" data-type="error" role="alert"><%= Web.html(portfolioError) %></p><% } %>
<% if ("1".equals(request.getParameter("saved"))) { %><p class="auth-message" data-type="success" role="status">Material guardado correctamente.</p><% } %>
<% if ("1".equals(request.getParameter("removed"))) { %><p class="auth-message" data-type="success" role="status">Material eliminado de tu portafolio.</p><% } %>
<%
    String flash = (String) session.getAttribute("portfolioMessage");
    if (flash != null) { %><p class="auth-message" role="status" data-type="<%= Web.html(session.getAttribute("portfolioMessageType")) %>"><%= Web.html(flash) %></p><%
    session.removeAttribute("portfolioMessage"); session.removeAttribute("portfolioMessageType"); }
%>
<div class="portfolio-layout">
<section class="card panel upload-card" aria-labelledby="upload-title">
<h2 class="section-title" id="upload-title">Agregar material</h2>
<form id="upload-form" action="portfolio-action" method="POST" enctype="multipart/form-data">
<%= Web.csrfInput(session) %><input type="hidden" name="action" value="save">
<input class="file-input" type="file" name="file" id="material-file" accept=".png,.jpg,.jpeg,.gif,.webp,.mp4,.webm,.mp3,.wav,.ogg,.pdf,.doc,.docx">
<button class="drop-zone" id="drop-zone" type="button" aria-controls="material-file" style="width:100%">
<span><strong>Seleccionar un archivo</strong><br>También puedes arrastrarlo aquí.</span></button>
<p class="form-note">Hasta 10 MB por archivo: fotos, videos MP4/WebM, audio MP3/WAV/OGG, PDF o Word. Para archivos más grandes, usa un enlace externo.</p>
<p class="selected-file" id="selected-file" hidden></p>
<button class="text-button" id="clear-material-file" type="button" hidden>Quitar archivo seleccionado</button>
<div class="form-grid" style="margin-top:16px">
<label class="field"><span class="field-label">Tipo de material</span><select class="select" name="type">
<option value="image">Foto / headshot</option><option value="video">Video / reel</option><option value="document">Documento / audio</option></select></label>
<label class="field"><span class="field-label">Nombre visible</span><input class="input" name="name" maxlength="200" required placeholder="Ej. Monólogo dramático"></label>
<label class="field span-2"><span class="field-label">Etiquetas</span><input class="input" name="tags" maxlength="255" placeholder="Drama, canto, headshot"><span class="field-hint">Sepáralas con comas.</span></label>
<label class="field span-2"><span class="field-label">O usar un enlace externo</span><input class="input" type="url" name="externalUrl" maxlength="2048" placeholder="https://youtube.com/…"><span class="field-hint">Elige archivo o enlace externo para cada material.</span></label>
</div>
<div class="progress-shell" id="upload-progress" role="progressbar" aria-valuemin="0" aria-valuemax="100" hidden aria-label="Progreso de carga"><div class="progress-bar" id="upload-progress-bar"></div></div>
<button class="button" type="submit" style="width:100%;margin-top:16px">Guardar material</button>
</form></section>
<section aria-labelledby="materials-title"><h2 class="section-title" id="materials-title">Material organizado</h2>
<div class="material-grid" id="material-grid">
<% for (Portfolio.Item item : materials) { %>
<article class="card panel material-item" data-material-id="<%= item.id() %>">
<span class="badge"><%= "image".equals(item.type()) ? "Foto" : "video".equals(item.type()) ? "Video" : "Documento / audio" %></span>
<h3><%= Web.html(item.name()) %></h3><p><%= Web.html(item.tags()) %></p>
<% if (item.filename() != null) { %><p class="form-note"><%= Web.html(item.filename()) %> · <%= Math.max(1,item.size()/1024) %> KB</p><% } %>
<div class="form-actions">
<% if (item.url() != null && (item.filename() != null || Web.httpLink(item.url()))) { %>
<a class="button secondary small" href="<%= Web.html(item.url()) %>" target="_blank" rel="noopener noreferrer">Ver material</a><% } %>
<% if (item.filename() != null) { %><a class="text-button" href="material?id=<%= item.id() %>&amp;download=1">Descargar</a><% } %>
<form class="delete-material-form" action="portfolio-action" method="POST">
<%= Web.csrfInput(session) %><input type="hidden" name="action" value="delete"><input type="hidden" name="id" value="<%= item.id() %>">
<button class="button danger small" type="submit">Eliminar</button></form></div></article>
<% } if (materials.isEmpty() && portfolioError.isEmpty()) { %><div class="empty-state card panel"><p>Aún no has agregado materiales a tu portafolio.</p></div><% } %>
</div></section></div></main><nav class="mobile-nav" id="mobile-nav"></nav></div></div>
</body></html>
