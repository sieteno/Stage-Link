<?php
session_start();
if (empty($_SESSION['id_usuario'])) { header('Location: login.php'); exit; }
echo 'Hola, ' . htmlspecialchars($_SESSION['nombre']) . ' (' . $_SESSION['rol'] . ')';