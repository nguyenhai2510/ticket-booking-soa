#!/bin/sh
set -eu

# DSNs must omit passwords; use PGPASSFILE or the environment for authentication.
: "${EVENTPASS_USER_DSN:?Set EVENTPASS_USER_DSN}"
: "${EVENTPASS_EVENT_DSN:?Set EVENTPASS_EVENT_DSN}"
: "${EVENTPASS_BOOKING_DSN:?Set EVENTPASS_BOOKING_DSN}"
mode=${1:-}
case "$mode" in fresh|upgrade) ;; *) echo 'Usage: migrate-deployment.sh fresh|upgrade' >&2; exit 2 ;; esac
root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)

run_file() { psql -X --set ON_ERROR_STOP=1 --single-transaction --dbname "$1" --file "$root/$2"; }
db_id() { psql -X -A -t --set ON_ERROR_STOP=1 --dbname "$1" -c "SELECT coalesce(inet_server_addr()::text, 'local') || ':' || coalesce(inet_server_port()::text, 'socket') || '/' || current_database() || '/' || current_schema()"; }
user_id=$(db_id "$EVENTPASS_USER_DSN")
event_id=$(db_id "$EVENTPASS_EVENT_DSN")
booking_id=$(db_id "$EVENTPASS_BOOKING_DSN")
if [ "$user_id" = "$event_id" ] || [ "$user_id" = "$booking_id" ] || [ "$event_id" = "$booking_id" ]; then
  echo 'Each service needs a separate database/schema.' >&2; exit 2
fi

if [ "$mode" = fresh ]; then
  # Check all databases before changing any; never use fresh mode on existing data.
  for dsn in "$EVENTPASS_USER_DSN" "$EVENTPASS_EVENT_DSN" "$EVENTPASS_BOOKING_DSN"; do
    psql -X --set ON_ERROR_STOP=1 --dbname "$dsn" -c "DO \$\$ BEGIN IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace WHERE n.nspname=current_schema() AND c.relkind IN ('r','p','v','m','f','S')) THEN RAISE EXCEPTION 'Fresh mode requires an empty schema'; END IF; END \$\$;"
  done
  run_file "$EVENTPASS_EVENT_DSN" deployment/bootstrap/event-base.sql
  run_file "$EVENTPASS_BOOKING_DSN" deployment/bootstrap/booking-base.sql
else
  # Do not invent inventory evidence for legacy outstanding reservations.
  run_file "$EVENTPASS_BOOKING_DSN" booking-service/migrations/2026-12-18-inventory-preflight.sql
fi

for file in user-service/src/main/resources/db/migration/V1__user_login.sql user-service/src/main/resources/db/migration/V2__account_links.sql user-service/src/main/resources/db/migration/V3__google.sql user-service/src/main/resources/db/migration/V4__access.sql; do run_file "$EVENTPASS_USER_DSN" "$file"; done
for file in event-service/migrations/2026-12-17-ticket-limit.sql event-service/migrations/2026-12-18-inventory-ledger.sql event-service/migrations/2026-12-20-event-drafts.sql event-service/migrations/2026-12-20-event-lifecycle.sql event-service/migrations/2026-12-20-demo-dataset.sql event-service/migrations/2026-12-21-branding.sql; do run_file "$EVENTPASS_EVENT_DSN" "$file"; done
for file in booking-service/migrations/2026-12-17-active-booking.sql booking-service/migrations/2026-12-18-sepay-transactions.sql booking-service/migrations/2026-12-18-cancellation-reason.sql booking-service/migrations/2026-12-18-reconciliation.sql booking-service/migrations/2026-12-19-booking-contact.sql booking-service/migrations/2026-12-19-checkout-status-index.sql booking-service/migrations/2026-12-19-issued-tickets.sql booking-service/migrations/2026-12-19-ticket-email.sql booking-service/migrations/2026-12-20-event-change-email.sql booking-service/migrations/2026-12-20-admin-operations.sql booking-service/migrations/2026-12-20-demo-dataset.sql; do run_file "$EVENTPASS_BOOKING_DSN" "$file"; done
echo 'Migrations applied. Start services only after all commands succeed.'
