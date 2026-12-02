#!/usr/bin/env bash
set -eo pipefail

export PHP_AUTH_URL="http://127.0.0.1:9001"
if [ -z "$PHP_AUTH_TOKEN" ]; then
    PHP_AUTH_TOKEN="$(php -r 'echo bin2hex(random_bytes(32));')"
    export PHP_AUTH_TOKEN
fi

php_pid=""
tomcat_pid=""
cleanup() {
    trap - EXIT TERM INT
    if [ -n "$tomcat_pid" ]; then kill -TERM "$tomcat_pid" 2>/dev/null || true; fi
    if [ -n "$php_pid" ]; then kill -TERM "$php_pid" 2>/dev/null || true; fi
    wait 2>/dev/null || true
}
trap cleanup EXIT
trap 'exit 143' TERM
trap 'exit 130' INT

# PHP usa prefork. Se normaliza también en el arranque del contenedor.
a2dismod -f mpm_event mpm_worker >/dev/null
a2enmod mpm_prefork >/dev/null
apache2ctl -t -D FOREGROUND
active_mpm="$(apache2ctl -M -D FOREGROUND | awk '$1 ~ /^mpm_/ {print $1}')"
if [ "$active_mpm" != mpm_prefork_module ]; then
    echo "StageLink: Apache debe cargar únicamente mpm_prefork." >&2
    exit 1
fi

apache2-foreground &
php_pid=$!
ready=0
for attempt in {1..80}; do
    if ! kill -0 "$php_pid" 2>/dev/null; then
        echo "StageLink: no se pudo iniciar PHP." >&2
        exit 1
    fi
    if php -r '$c=stream_context_create(["http"=>["timeout"=>1,"header"=>"X-StageLink-Token: ".getenv("PHP_AUTH_TOKEN")]]); $r=@file_get_contents(getenv("PHP_AUTH_URL")."/health.php",false,$c); $j=$r===false?null:json_decode($r,true); exit(is_array($j)&&($j["ok"]??false)?0:1);'; then
        ready=1
        break
    fi
    sleep 0.1
done
if [ "$ready" != 1 ]; then
    echo "StageLink: PHP no superó la comprobación de arranque." >&2
    exit 1
fi

port="$PORT"
if [ -z "$port" ]; then port=8080; fi
if ! [[ "$port" =~ ^[0-9]+$ ]] || (( port < 1 || port > 65535 || port == 9001 )); then
    echo "StageLink: PORT debe ser un puerto válido diferente de 9001." >&2
    exit 1
fi
if [ "$port" != 8080 ]; then
    server_base="$CATALINA_BASE"
    if [ -z "$server_base" ]; then server_base="$CATALINA_HOME"; fi
    sed -i "s/port=\"8080\"/port=\"$port\"/" "$server_base/conf/server.xml"
fi
echo "StageLink: registro e inicio de sesión conectados a PHP."
"$CATALINA_HOME/bin/catalina.sh" run &
tomcat_pid=$!
set +e
wait -n "$php_pid" "$tomcat_pid"
status=$?
set -e
if [ "$status" = 0 ]; then status=1; fi
exit "$status"
