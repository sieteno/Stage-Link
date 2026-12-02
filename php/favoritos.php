<?php
require 'conexion.php';
session_start();
if (empty($_SESSION['user_id'])) {
    header('Location: login.php');
    exit;
}
$usuario_id = (int)$_SESSION['user_id'];
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $accion = $_POST['accion'] ?? '';
    $audicion_id = (int)($_POST['audicion_id'] ?? 0);
    if ($audicion_id > 0 && $accion === 'agregar') {
        $q = $pdo->prepare('INSERT IGNORE INTO favorito (usuario_id, audicion_id) VALUES (?, ?)');
        $q->execute([$usuario_id, $audicion_id]);
    } elseif ($audicion_id > 0 && $accion === 'quitar') {
        $q = $pdo->prepare('DELETE FROM favorito WHERE usuario_id = ? AND audicion_id = ?');
        $q->execute([$usuario_id, $audicion_id]);
    }
    header('Location: favoritos.php');
    exit;
}
$q = $pdo->prepare('SELECT a.id, a.titulo, a.tipo, a.lugar
                    FROM favorito f
                    JOIN audicion a ON a.id = f.audicion_id
                    WHERE f.usuario_id = ?
                    ORDER BY a.id DESC');
$q->execute([$usuario_id]);
$favoritos = $q->fetchAll(PDO::FETCH_ASSOC);
?>
<!doctype html>
<meta charset="utf-8">
<title>Favoritos</title>
<h1>Mis favoritos</h1>
<a href="convocatorias.php">Convocatorias</a> | <a href="logout.php">Cerrar sesión</a>
<?php foreach ($favoritos as $f): ?>
  <article>
    <h2><?= htmlspecialchars($f['titulo']) ?></h2>
    <p><?= htmlspecialchars($f['tipo']) ?> - <?= htmlspecialchars($f['lugar'] ?? '') ?></p>
    <form method="post">
      <input type="hidden" name="accion" value="quitar">
      <input type="hidden" name="audicion_id" value="<?= (int)$f['id'] ?>">
      <button>Quitar</button>
    </form>
  </article>
<?php endforeach; ?>