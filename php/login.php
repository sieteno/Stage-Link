<?php
require 'conexion.php';
require 'passwords.php';
session_start();
$mensaje = '';
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $correo = strtolower(trim($_POST['correo'] ?? ''));
    $clave  = $_POST['clave'] ?? '';
    $q = $pdo->prepare('SELECT id_usuario, nombre, hash_contrasena, rol, activo
                        FROM usuario WHERE correo = ?');
    $q->execute([$correo]);
    $u = $q->fetch(PDO::FETCH_ASSOC);
    if ($u && (int)$u['activo'] === 1 && password_matches($clave, $u['hash_contrasena'])) {
        session_regenerate_id(true);
        $_SESSION['id_usuario'] = $u['id_usuario'];
        $_SESSION['nombre'] = $u['nombre'];
        $_SESSION['rol'] = $u['rol'];
        header('Location: perfil.php');
        exit;
    }
    $mensaje = 'Correo o contraseña incorrectos.';
}
?>
<!doctype html>
<meta charset="utf-8">
<title>Iniciar sesión</title>
<h1>Iniciar sesión</h1>
<p><?= htmlspecialchars($mensaje) ?></p>
<form method="post">
  <input name="correo" type="email" placeholder="Correo" required>
  <input name="clave" type="password" placeholder="Contraseña" required>
  <button>Entrar</button>
</form>
<a href="registro.php">Crear cuenta</a>