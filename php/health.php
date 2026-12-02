<?php
declare(strict_types=1);
require_once __DIR__ . '/api.php';
api('GET', function(array $body): array {
    if (!extension_loaded('pdo_mysql')) throw new RuntimeException('Falta pdo_mysql.');
    return ['body' => ['service' => 'php-accounts']];
});
