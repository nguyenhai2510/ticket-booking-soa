#!/bin/sh

# Restore trusted PostgreSQL 15 archives into three pre-created, isolated databases.
set +x
set -eu
umask 077

fail() {
    printf 'Restore failed: %s\n' "$*" >&2
    exit 1
}

[ "$#" -eq 1 ] || fail 'usage: sh scripts/restore.sh BACKUP_SET_DIR'
[ "${EVENTPASS_RESTORE_CONFIRM:-}" = isolated ] ||
    fail 'set EVENTPASS_RESTORE_CONFIRM=isolated after verifying the targets'
[ -n "${EVENTPASS_RESTORE_USER_DSN:-}" ] &&
    [ -n "${EVENTPASS_RESTORE_EVENT_DSN:-}" ] &&
    [ -n "${EVENTPASS_RESTORE_BOOKING_DSN:-}" ] ||
    fail 'set all three EVENTPASS_RESTORE_*_DSN variables'

backup_dir=${1%/}
[ -n "$backup_dir" ] || fail 'provide a backup-set directory'
case "$backup_dir" in
    /*) ;;
    *) backup_dir="$(pwd -P)/${backup_dir#./}" ;;
esac
case "${backup_dir##*/}" in
    [0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]T[0-9][0-9][0-9][0-9][0-9][0-9]Z) ;;
    *) fail 'backup-set directory must be named YYYYMMDDTHHMMSSZ' ;;
esac
physical_dir=$(CDPATH= cd -P "$backup_dir" 2>/dev/null && pwd -P) ||
    fail 'backup-set directory is unavailable'
[ "$backup_dir" = "$physical_dir" ] ||
    fail 'use a direct backup-set path without symlinks or traversal'

for file in SHA256SUMS user.dump event.dump booking.dump; do
    [ ! -L "$backup_dir/$file" ] && [ -f "$backup_dir/$file" ] &&
        [ -s "$backup_dir/$file" ] || fail "missing or invalid $file"
done

work_dir=$(mktemp -d /tmp/eventpass-restore.XXXXXXXX) ||
    fail 'could not create a private restore directory'
trap 'rm -f "$work_dir/user.dump" "$work_dir/event.dump" "$work_dir/booking.dump" "$work_dir/SHA256SUMS" "$work_dir/computed"; rmdir "$work_dir"' 0
trap 'exit 1' HUP INT TERM

# Validate and restore the same private copies.
for file in SHA256SUMS user.dump event.dump booking.dump; do
    cp -P "$backup_dir/$file" "$work_dir/$file" || fail "could not stage $file"
    [ ! -L "$work_dir/$file" ] && [ -f "$work_dir/$file" ] ||
        fail "invalid file staged for $file"
done
(
    cd "$work_dir"
    sha256sum user.dump event.dump booking.dump > computed
    cmp -s SHA256SUMS computed
) || fail 'backup manifest is invalid or an archive checksum differs'

for service in user event booking; do
    [ "$(head -c 5 "$work_dir/$service.dump")" = PGDMP ] ||
        fail "$service.dump is not a PostgreSQL custom-format archive"
    pg_restore --file=/dev/null "$work_dir/$service.dump" >/dev/null 2>&1 ||
        fail "$service.dump is unreadable or incompatible with pg_restore"
done

check_target() {
    target=$1
    dsn=$2
    result=$(psql --no-psqlrc --no-password --quiet --tuples-only --no-align \
        --dbname="$dsn" --set=ON_ERROR_STOP=1 --set=target="$target" 2>/dev/null <<'SQL'
SELECT CASE
    WHEN pg_catalog.current_database() <> :'target' THEN 'wrong database name'
    WHEN EXISTS (
        SELECT FROM pg_catalog.pg_namespace
        WHERE nspname NOT IN ('public', 'pg_catalog', 'information_schema', 'pg_toast')
    ) OR EXISTS (
        -- PostgreSQL 15 reserves object OIDs below 16384 for initialization.
        SELECT FROM pg_catalog.pg_depend WHERE objid >= 16384
    ) OR EXISTS (
        SELECT FROM pg_catalog.pg_largeobject_metadata
    ) OR EXISTS (
        SELECT FROM pg_catalog.pg_publication
    ) THEN 'database contains user objects'
    ELSE 'ready'
END;
SQL
    ) || fail "could not check $target"
    [ "$result" = ready ] || fail "$target is not an empty restore target"
}

check_target restore_user "$EVENTPASS_RESTORE_USER_DSN"
check_target restore_event "$EVENTPASS_RESTORE_EVENT_DSN"
check_target restore_booking "$EVENTPASS_RESTORE_BOOKING_DSN"

restore_database() {
    service=$1
    dsn=$2
    pg_restore --dbname="$dsn" --no-password --single-transaction \
        --no-owner --no-privileges "$work_dir/$service.dump" >/dev/null 2>&1 ||
        fail "restore_$service rolled back its restore. Earlier targets may already be restored."
    printf 'Restored restore_%s\n' "$service"
}

restore_database user "$EVENTPASS_RESTORE_USER_DSN"
restore_database event "$EVENTPASS_RESTORE_EVENT_DSN"
restore_database booking "$EVENTPASS_RESTORE_BOOKING_DSN"
