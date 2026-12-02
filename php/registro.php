<?php
declare(strict_types=1);
require_once __DIR__ . '/api.php';
require_once __DIR__ . '/conexion.php';
require_once __DIR__ . '/passwords.php';

api('POST', function(array $body): array {
    $name = trim(input_string($body, 'nombre'));
    $email = strtolower(trim(input_string($body, 'correo')));
    $password = input_string($body, 'clave');
    $role = input_string($body, 'rol');
    if ($name === '' || java_string_length($name) > 80 || java_string_length($email) > 254
        || !preg_match('/^[^\s@]+@[^\s@]+\.[^\s@]+$/uD', $email)
        || !in_array($role, ['actor', 'producer'], true)) {
        throw new ApiError(400, 'Revisa el nombre, el correo y el tipo de cuenta.');
    }
    if (!valid_new_password($password)) {
        throw new ApiError(400, 'La contraseña debe tener entre 8 y 128 caracteres.');
    }
    try {
        $pdo = database();
        $query = $pdo->prepare('INSERT INTO usuario (nombre,rol,correo,hash_contrasena) VALUES (?,?,?,?)');
        $query->execute([$name, $role, $email, hash_password($password)]);
    } catch (PDOException $error) {
        if (($error->errorInfo[1] ?? null) === 1062) throw new ApiError(409, 'El correo ya está registrado.');
        throw $error;
    }
    return ['status' => 201, 'body' => ['id' => (int)$pdo->lastInsertId()]];
});
