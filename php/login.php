<?php
declare(strict_types=1);
require_once __DIR__ . '/api.php';
require_once __DIR__ . '/conexion.php';
require_once __DIR__ . '/passwords.php';
require_once __DIR__ . '/perfil.php';

api('POST', function(array $body): array {
    $email = strtolower(trim(input_string($body, 'correo')));
    $password = input_string($body, 'clave');
    if (java_string_length($email) > 254 || strlen($password) > 4096) {
        throw new ApiError(400, 'Revisa el correo y la contraseña.');
    }
    $pdo = database();
    $query = $pdo->prepare('SELECT id,nombre,rol,hash_contrasena,perfil_actor_json,perfil_productora_json FROM usuario WHERE correo=?');
    $query->execute([$email]);
    $user = $query->fetch();
    if (!$user || !password_matches($password, $user['hash_contrasena'])) {
        throw new ApiError(401, 'Correo o contraseña incorrectos.');
    }
    $profile = account_profile($user);
    if (!str_starts_with($user['hash_contrasena'], PW_PREFIX)) {
        $upgrade = $pdo->prepare('UPDATE usuario SET hash_contrasena=? WHERE id=? AND hash_contrasena=?');
        $upgrade->execute([hash_password($password), $user['id'], $user['hash_contrasena']]);
    }
    return ['body' => ['user' => $profile]];
});
