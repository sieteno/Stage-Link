<?php
declare(strict_types=1);

const PW_PREFIX = 'pbkdf2-sha256$';
const PW_ITERATIONS = 600000;

function b64url_encode(string $data): string {
    return rtrim(strtr(base64_encode($data), '+/', '-_'), '=');
}

function b64url_decode(string $value): string|false {
    if (!preg_match('/^[A-Za-z0-9_-]*$/D', $value) || strlen($value) % 4 === 1) {
        return false;
    }
    $pad = strlen($value) % 4;
    if ($pad) $value .= str_repeat('=', 4 - $pad);
    return base64_decode(strtr($value, '-_', '+/'), true);
}

function java_string_length(string $value): int {
    if (!preg_match('//u', $value)) return PHP_INT_MAX;
    return preg_match_all('/./us', $value)
        + preg_match_all('/[\x{10000}-\x{10FFFF}]/u', $value);
}

function valid_new_password(?string $password): bool {
    if ($password === null) return false;
    $size = java_string_length($password);
    return $size >= 8 && $size <= 128;
}

function hash_password(string $password): string {
    $salt = random_bytes(16);
    $hash = hash_pbkdf2('sha256', $password, $salt, PW_ITERATIONS, 32, true);
    return PW_PREFIX . b64url_encode($salt) . '$' . b64url_encode($hash);
}

function password_matches(?string $supplied, ?string $stored): bool {
    if ($supplied === null || $supplied === '' || $stored === null) return false;
    if (!str_starts_with($stored, PW_PREFIX)) return hash_equals($stored, $supplied);
    $parts = explode('$', substr($stored, strlen(PW_PREFIX)));
    if (count($parts) !== 2) return false;
    $salt = b64url_decode($parts[0]);
    $expected = b64url_decode($parts[1]);
    if ($salt === false || $expected === false || strlen($salt) !== 16 || strlen($expected) !== 32) {
        return false;
    }
    $actual = hash_pbkdf2('sha256', $supplied, $salt, PW_ITERATIONS, 32, true);
    return hash_equals($expected, $actual);
}
