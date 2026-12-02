<?php
declare(strict_types=1);

final class ApiError extends RuntimeException {
    public function __construct(public readonly int $status, string $message) {
        parent::__construct($message);
    }
}

function api_response(int $status, array $body): never {
    http_response_code($status);
    header('Content-Type: application/json; charset=UTF-8');
    header('Cache-Control: no-store');
    header('X-Content-Type-Options: nosniff');
    echo json_encode($body, JSON_THROW_ON_ERROR | JSON_UNESCAPED_UNICODE);
    exit;
}

function api(string $method, callable $handler): never {
    try {
        $expected = getenv('PHP_AUTH_TOKEN');
        $supplied = $_SERVER['HTTP_X_STAGELINK_TOKEN'] ?? '';
        if ($expected === false || strlen($expected) < 32 || !hash_equals($expected, $supplied)) {
            throw new ApiError(403, 'Acceso no permitido.');
        }
        if (($_SERVER['REQUEST_METHOD'] ?? '') !== $method) {
            header('Allow: ' . $method);
            throw new ApiError(405, 'Método no permitido.');
        }
        $body = [];
        if ($method === 'POST') {
            if ((int)($_SERVER['CONTENT_LENGTH'] ?? 0) > 16384) {
                throw new ApiError(413, 'La solicitud es demasiado grande.');
            }
            $raw = file_get_contents('php://input', false, null, 0, 16385);
            if ($raw === false || strlen($raw) > 16384) throw new ApiError(413, 'La solicitud es demasiado grande.');
            try { $body = json_decode($raw, true, 16, JSON_THROW_ON_ERROR); }
            catch (JsonException $error) { throw new ApiError(400, 'Solicitud no válida.'); }
            if (!is_array($body)) throw new ApiError(400, 'Solicitud no válida.');
        }
        $result = $handler($body);
        api_response($result['status'] ?? 200, ['ok' => true] + ($result['body'] ?? []));
    } catch (ApiError $error) {
        api_response($error->status, ['ok' => false, 'message' => $error->getMessage()]);
    } catch (Throwable $error) {
        error_log('StageLink PHP: ' . get_class($error) . ' (código ' . $error->getCode() . ') en ' . basename($error->getFile()) . ':' . $error->getLine());
        api_response(503, ['ok' => false, 'message' => 'El servicio de cuentas no está disponible en este momento.']);
    }
}

function input_string(array $body, string $key): string {
    $value = $body[$key] ?? '';
    if (!is_string($value)) throw new ApiError(400, 'Revisa los datos del formulario.');
    return $value;
}
