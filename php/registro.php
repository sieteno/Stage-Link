<?php
require 'conexion.php';
require 'passwords.php';
$mensaje = '';
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $nombre   = trim($_POST['nombre'] ?? '');
    $apellido = trim($_POST['apellido'] ?? '');
    $correo   = strtolower(trim($_POST['correo'] ?? ''));
    $clave    = $_POST['clave'] ?? '';
    $rol      = $_POST['rol'] ?? '';
    if ($nombre === '' || $apellido === '' || !filter_var($correo, FILTER_VALIDATE_EMAIL)) {
        $mensaje = 'Revisa nombre, apellido y correo.';
    } elseif (!in_array($rol, ['ACTOR', 'RECLUTADOR'], true)) {
        $mensaje = 'Elige un rol válido.';
    } elseif (!valid_new_password($clave)) {
        $mensaje = 'La contraseña debe tener entre 8 y 128 caracteres.';
    } else {
        $q = $pdo->prepare('SELECT 1 FROM usuario WHERE correo = ?');
        $q->execute([$correo]);
        if ($q->fetch()) {
            $mensaje = 'Ese correo ya está registrado.';
        } else {
            $q = $pdo->prepare('INSERT INTO usuario
                (nombre, apellido, correo, hash_contrasena, rol, activo, creado_en, actualizado_en)
                VALUES (?, ?, ?, ?, ?, 1, NOW(), NOW())');
            $q->execute([$nombre, $apellido, $correo, hash_password($clave), $rol]);
            $mensaje = 'Cuenta creada. Ya puedes iniciar sesión.';
        }
    }
}
?>
<!doctype html>
<meta charset="utf-8">
<title>Crear cuenta</title>
<h1>Crear cuenta</h1>
<p><?= htmlspecialchars($mensaje) ?></p>
<form method="post">
  <input name="nombre" placeholder="Nombre" required>
  <input name="apellido" placeholder="Apellido" required>
  <input name="correo" type="email" placeholder="Correo" required>
  <input name="clave" type="password" placeholder="Contraseña" required>
  <select name="rol">
    <option value="ACTOR">Actor</option>
    <option value="RECLUTADOR">Reclutador</option>
  </select>
  <button>Registrarme</button>
</form>
<a href="login.php">Ya tengo cuenta</a>
