<?php
declare(strict_types=1);

function connection_value(string $primary, string $alias, bool $allowEmpty = false): string {
    $value = getenv($primary);
    if ($value === false) $value = getenv($alias);
    if ($value === false || (!$allowEmpty && trim($value) === '')) {
        throw new RuntimeException('Falta una variable de conexión de MySQL.');
    }
    return $value;
}

function database(): PDO {
    $jdbc = getenv('JDBC_URL');
    if ($jdbc !== false && trim($jdbc) !== '') {
        if (!str_starts_with($jdbc, 'jdbc:mysql://')) throw new RuntimeException('JDBC_URL no es una conexión MySQL.');
        $parts = parse_url(substr($jdbc, 5));
        if ($parts === false || empty($parts['host']) || empty($parts['path'])) {
            throw new RuntimeException('Revisa JDBC_URL.');
        }
        $host = $parts['host'];
        $port = (string)($parts['port'] ?? 3306);
        $name = rawurldecode(ltrim($parts['path'], '/'));
    } else {
        $host = connection_value('MYSQLHOST', 'DB_HOST');
        $port = connection_value('MYSQLPORT', 'DB_PORT');
        $name = connection_value('MYSQLDATABASE', 'DB_NAME');
    }
    if (!preg_match('/^[0-9]+$/D', $port) || (int)$port < 1 || (int)$port > 65535
        || strpbrk($host . $name, ";\r\n") !== false || $name === '') {
        throw new RuntimeException('Revisa la dirección de MySQL.');
    }
    return new PDO(
        "mysql:host=$host;port=$port;dbname=$name;charset=utf8mb4",
        connection_value('MYSQLUSER', 'DB_USER'),
        connection_value('MYSQLPASSWORD', 'DB_PASS', true),
        [PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
         PDO::ATTR_EMULATE_PREPARES => false,
         PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
         PDO::ATTR_TIMEOUT => 5]
    );
}
