#!/bin/sh
# Linux host, from the same Compose project directory used at deployment.
set -eu
umask 077
: "${EVENTPASS_BACKUP_ROOT:?Set a dedicated absolute backup directory}"
case "$EVENTPASS_BACKUP_ROOT" in /*) ;; *) exit 2 ;; esac
[ -d "$EVENTPASS_BACKUP_ROOT" ] && [ -r .env.migration.local ] &&
    [ -r .pgpass.migration ] && [ -r scripts/backup.sh ] || exit 2
exec 9>"$EVENTPASS_BACKUP_ROOT/.daily.lock"
flock -n 9 || exit 1
compose() { docker compose --env-file .env.production.local -f docker-compose.prod.yml "$@"; }
docker image inspect postgres:15-alpine >/dev/null
running=$(compose ps --status running --services)
set -- api-gateway booking-service event-service user-service
for service do
    printf '%s\n' "$running" | grep -Fxq "$service" || {
        echo "Not scheduled for backup: $service is not running" >&2
        exit 1
    }
done

# Re-open the same running set even after a failed dump or partial stop.
resume() {
    result=$?
    trap - EXIT HUP INT TERM
    compose start api-gateway booking-service event-service user-service || result=1
    exit "$result"
}
trap resume EXIT
trap 'exit 1' HUP INT TERM
compose stop -t 60 api-gateway
compose stop -t 60 booking-service event-service user-service
remaining=$(compose ps --status running --services)
for service do
    if printf '%s\n' "$remaining" | grep -Fxq "$service"; then exit 1; fi
done
docker run --rm --pull never --network host --env-file .env.migration.local \
    -e EVENTPASS_WRITERS_STOPPED=yes -e PGCONNECT_TIMEOUT=10 \
    --mount "type=bind,src=$PWD/scripts/backup.sh,dst=/backup.sh,readonly" \
    --mount "type=bind,src=$PWD/.pgpass.migration,dst=/run/pgpass,readonly" \
    --mount "type=bind,src=$EVENTPASS_BACKUP_ROOT,dst=/sets" \
    postgres:15-alpine sh /backup.sh /sets
