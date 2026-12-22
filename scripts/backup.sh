#!/bin/sh
set -eu
umask 077
export LC_ALL=C

fail() {
  printf '%s\n' "$*" >&2
  exit 1
}

[ "$#" -eq 1 ] && [ -n "$1" ] || fail 'Usage: sh scripts/backup.sh BACKUP_ROOT'
[ "${EVENTPASS_WRITERS_STOPPED:-}" = yes ] || fail 'Stop all application writers, then set EVENTPASS_WRITERS_STOPPED=yes.'
# Keep passwords out of DSNs. Use PGPASSFILE or the environment for authentication.
: "${EVENTPASS_USER_DSN:?Set EVENTPASS_USER_DSN}"
: "${EVENTPASS_EVENT_DSN:?Set EVENTPASS_EVENT_DSN}"
: "${EVENTPASS_BOOKING_DSN:?Set EVENTPASS_BOOKING_DSN}"

case "$1" in
  /*) root=$1 ;;
  *) root=./$1 ;;
esac
mkdir -p "$root" || fail 'Could not create the backup root.'
root=$(CDPATH= cd -P "$root" && pwd -P) || fail 'Could not resolve the backup root.'
lock=$root/.eventpass-backup.lock
mkdir "$lock" 2>/dev/null || fail 'Could not acquire the backup lock. Check permissions and whether another backup is running.'
work=

remove_set() {
  rm -f "$1/user.dump" "$1/event.dump" "$1/booking.dump" "$1/SHA256SUMS" && rmdir "$1"
}

cleanup() {
  if [ -n "$work" ]; then
    remove_set "$work" || :
  fi
  if [ -d "$lock/retired" ]; then
    remove_set "$lock/retired" || :
  fi
  rmdir "$lock" || :
}

trap cleanup 0
trap 'exit 1' HUP INT TERM

quiet_database_id() {
  id=$(psql -XqAtw --set ON_ERROR_STOP=1 --dbname "$2" -c "
    SELECT CASE WHEN EXISTS (
      SELECT FROM pg_stat_activity
      WHERE datname = current_database() AND pid <> pg_backend_pid()
        AND (backend_type = 'client backend' OR backend_type IS NULL)
    ) THEN 'busy' ELSE extract(epoch FROM pg_postmaster_start_time())::text || '/' || oid::text END
    FROM pg_database WHERE datname = current_database()" 2>/dev/null) || fail "Could not check the $1 database. Check the connection and credentials."
  [ -n "$id" ] || fail "Could not identify the $1 database."
  [ "$id" != busy ] || fail "The $1 database has other client connections. Stop writers and close connections before retrying."
  case "$1" in
    user) tables='users' ;;
    event) tables='events,ticket_categories,event_images,site_branding,site_banners' ;;
    booking) tables='bookings,booking_items,issued_tickets,sepay_transactions' ;;
  esac
  exists=$(psql -XqAtw --set ON_ERROR_STOP=1 --dbname "$2" -c "
    SELECT bool_and(to_regclass(t) IS NOT NULL)
    FROM unnest(string_to_array('$tables', ',')) AS t" 2>/dev/null) || fail "Could not inspect $1 tables."
  [ "$exists" = t ] || fail "Missing required tables in the $1 database."
  printf '%s\n' "$id"
}

user_id=$(quiet_database_id user "$EVENTPASS_USER_DSN")
event_id=$(quiet_database_id event "$EVENTPASS_EVENT_DSN")
booking_id=$(quiet_database_id booking "$EVENTPASS_BOOKING_DSN")
if [ "$user_id" = "$event_id" ] || [ "$user_id" = "$booking_id" ] || [ "$event_id" = "$booking_id" ]; then
  fail 'Backup requires three distinct databases.'
fi

stamp=$(date -u +%Y%m%dT%H%M%SZ)
destination=$root/$stamp
[ ! -e "$destination" ] && [ ! -L "$destination" ] || fail 'A backup path already exists for the current UTC second.'
work=$(mktemp -d "$root/.eventpass-backup.XXXXXX") || fail 'Could not create a private backup directory.'

dump_database() {
  pg_dump --no-password --format=custom --file "$work/$1.dump" --dbname "$2" 2>/dev/null || fail "Could not dump the $1 database."
  pg_restore --exit-on-error --file=/dev/null "$work/$1.dump" 2>/dev/null || fail "Could not read the complete $1 archive."
}

dump_database user "$EVENTPASS_USER_DSN"
dump_database event "$EVENTPASS_EVENT_DSN"
dump_database booking "$EVENTPASS_BOOKING_DSN"

verify_source() {
  current_id=$(quiet_database_id "$1" "$2") || exit 1
  [ "$current_id" = "$3" ] || fail "The $1 database identity changed during backup."
}

verify_source user "$EVENTPASS_USER_DSN" "$user_id"
verify_source event "$EVENTPASS_EVENT_DSN" "$event_id"
verify_source booking "$EVENTPASS_BOOKING_DSN" "$booking_id"

(cd "$work" && sha256sum user.dump event.dump booking.dump > SHA256SUMS) || fail 'Could not write backup checksums.'
mv "$work" "$destination" || fail 'Could not publish the backup set.'
work=
printf 'Published backup %s\n' "$stamp"

valid_set() (
  [ -d "$1" ] && [ ! -L "$1" ] && cd "$1" || return 1
  # Reject hidden or extra entries as well as symlinks and non-regular files.
  for entry in * .[!.]* ..?*; do
    case "$entry" in
      user.dump|event.dump|booking.dump|SHA256SUMS)
        [ -f "$entry" ] && [ ! -L "$entry" ] || return 1 ;;
      *) [ ! -e "$entry" ] && [ ! -L "$entry" ] || return 1 ;;
    esac
  done
  # The sentinel preserves trailing newlines in command substitutions.
  stored=$(cat SHA256SUMS 2>/dev/null && printf '.') || return 1
  computed=$(sha256sum user.dump event.dump booking.dump 2>/dev/null && printf '.') || return 1
  [ "$stored" = "$computed" ] || return 1
  for archive in user.dump event.dump booking.dump; do
    pg_restore --list "$archive" >/dev/null 2>&1 || return 1
  done
)

# Glob order under the C locale is ascending timestamp order. Prepending each
# validated set puts the newest first without splitting paths on whitespace.
set --
for candidate in "$root"/[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]T[0-9][0-9][0-9][0-9][0-9][0-9]Z; do
  if valid_set "$candidate"; then
    set -- "$candidate" "$@"
  fi
done

if [ "$#" -gt 7 ]; then
  [ "$1" = "$destination" ] || fail 'Backup published, but clock order is inconsistent. Rotation skipped.'
  shift 7
  for candidate do
    mv "$candidate" "$lock/retired" && remove_set "$lock/retired" || fail 'Backup published, but rotation could not finish.'
    printf 'Retired backup %s\n' "${candidate##*/}"
  done
fi
