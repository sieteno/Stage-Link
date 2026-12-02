<?php
require 'conexion.php';
session_start();
if (empty($_SESSION['user_id'])) {
    header('Location: login.php');
    exit;
}
if (strtoupper((string)($_SESSION['rol'] ?? '')) !== 'ACTOR') {
    http_response_code(403);
    exit('Solo los usuarios con rol ACTOR pueden postularse.');
}
$mensaje = '';
$audicion_id = (int)($_POST['audicion_id'] ?? $_GET['audicion_id'] ?? 0);
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $rol_id = trim($_POST['rol_id'] ?? 'general');
    $nombre_rol = trim($_POST['nombre_rol'] ?? '');
    $nota = trim($_POST['nota'] ?? '');
    if ($audicion_id <= 0 || $nombre_rol === '') {
        $mensaje = 'Completa los campos requeridos.';
    } else {
        try {
            $q = $pdo->prepare('INSERT INTO postulacion (audicion_id, actor_id, rol_id, nombre_rol, nota, estado)
                                VALUES (?, ?, ?, ?, ?, ?)');
            $q->execute([$audicion_id, (int)$_SESSION['user_id'], $rol_id ?: 'general', $nombre_rol, $nota, 'pending']);
            $mensaje = 'Postulación enviada.';
        } catch (PDOException $e) {
            $mensaje = (int)$e->getCode() === 23000
                ? 'Ya te postulaste a este rol en esta convocatoria.'
                : 'No se pudo guardar la postulación.';
        }
    }
}
?>
<!doctype html>
<meta charset="utf-8">
<title>Postularse</title>
<h1>Postularse</h1>
<p><?= htmlspecialchars($mensaje) ?></p>
<form method="post">
  <input type="hidden" name="audicion_id" value="<?= $audicion_id ?>">
  <input type="hidden" name="rol_id" value="general">
  <input name="nombre_rol" placeholder="Rol al que postulas" required>
  <textarea name="nota" placeholder="Nota"></textarea>
  <button>Enviar postulación</button>
</form>
<a href="convocatorias.php">Volver a convocatorias</a>