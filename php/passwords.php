<?php
const PW_PREFIX = 'pbkdf2-sha256$';
const PW_ITERATIONS = 600000;

function b64url_encode(string $d): string {
    return rtrim(strtr(base64_encode($d), '+/', '-_'), '=');
}

function b64url_decode(string $s) {
    $pad = strlen($s) % 4;
    if ($pad) $s .= str_repeat('=', 4 - $pad);
    return base64_decode(strtr($s, '-_', '+/'), true);
}

function valid_new_password(?string $p): bool {
    return $p !== null && strlen($p) >= 8 && strlen($p) <= 128;
}

function hash_password(string $password): string {
    $salt = random_bytes(16);
    $hash = hash_pbkdf2('sha256', $password, $salt, PW_ITERATIONS, 32, true);
    return PW_PREFIX . b64url_encode($salt) . '$' . b64url_encode($hash);
}

function password_matches(?string $supplied, ?string $stored): bool {
    if ($supplied === null || $supplied === '' || $stored === null) return false;
    if (strpos($stored, PW_PREFIX) !== 0) {
        return hash_equals($stored, $supplied);
    }
    $parts = explode('$', substr($stored, strlen(PW_PREFIX)));
    if (count($parts) !== 2) return false;
    $salt = b64url_decode($parts[0]);
    $expected = b64url_decode($parts[1]);
    if ($salt === false || $expected === false) return false;
    $actual = hash_pbkdf2('sha256', $supplied, $salt, PW_ITERATIONS, 32, true);
    return hash_equals($expected, $actual);
}