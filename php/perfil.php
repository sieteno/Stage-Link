<?php
declare(strict_types=1);
require_once __DIR__ . '/api.php';
require_once __DIR__ . '/conexion.php';

function account_profile(array $user): array {
    $role = $user['rol'];
    if (!in_array($role, ['actor', 'producer'], true)) throw new ApiError(401, 'Correo o contraseña incorrectos.');
    $json = $role === 'producer' ? $user['perfil_productora_json'] : $user['perfil_actor_json'];
    $profile = is_string($json) ? json_decode($json, true) : null;
    return ['id' => (int)$user['id'], 'name' => $user['nombre'], 'role' => $role,
        'hasAvatar' => is_array($profile) && is_string($profile['avatar'] ?? null) && $profile['avatar'] !== ''];
}

if (realpath($_SERVER['SCRIPT_FILENAME'] ?? '') === __FILE__) {
    api('POST', function(array $body): array {
        $id = $body['id'] ?? null;
        if (!is_int($id) || $id < 1) throw new ApiError(400, 'Revisa la cuenta.');
        $query = database()->prepare('SELECT id,nombre,rol,perfil_actor_json,perfil_productora_json FROM usuario WHERE id=?');
        $query->execute([$id]);
        $user = $query->fetch();
        if (!$user) throw new ApiError(404, 'No se encontró la cuenta.');
        return ['body' => ['user' => account_profile($user)]];
    });
}
