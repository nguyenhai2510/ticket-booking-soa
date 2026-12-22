#!/bin/sh
# Only invoked inside the disposable source container by check-recovery.ps1.
set -eu
[ "$HOSTNAME" = drill-source ] && [ "$PGHOST" = drill-source ] || exit 2
cd /workspace
export EVENTPASS_USER_DSN=source_user EVENTPASS_EVENT_DSN=source_event EVENTPASS_BOOKING_DSN=source_booking
export EVENTPASS_WRITERS_STOPPED=yes EVENTPASS_RESTORE_CONFIRM=isolated
export EVENTPASS_RESTORE_USER_DSN='host=drill-target dbname=restore_user'
export EVENTPASS_RESTORE_EVENT_DSN='host=drill-target dbname=restore_event'
export EVENTPASS_RESTORE_BOOKING_DSN='host=drill-target dbname=restore_booking'
for db in user event booking; do
    createdb "source_$db"
    createdb -h drill-target "restore_$db"
done
export PGOPTIONS='-c client_min_messages=warning'
sh scripts/migrate-deployment.sh fresh >/dev/null
sql() { psql -X -qAt -v ON_ERROR_STOP=1 -d "$@"; }
sql source_user <<'SQL'
INSERT INTO users(id,username,email,password,role)
VALUES ('11400000-0000-4000-8000-000000000001','recoverytest','drill@example.test','disabled','USER');
SQL
sql source_event -f event-service/demo/seed.sql
sql source_event <<'SQL'
INSERT INTO event_images(id,data) VALUES ('11400000-0000-4000-8000-000000000002',
 decode('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=','base64'));
UPDATE events SET image_url='/api/events/images/11400000-0000-4000-8000-000000000002' WHERE demo_seed_key='on-sale';
UPDATE ticket_categories SET available_quantity=99 WHERE id='10410000-0000-4000-8000-000000000003';
UPDATE site_branding SET site_name='Drill 114', privacy_policy='Privacy 114', terms_policy='Terms 114',
 logo=(SELECT data FROM event_images), favicon=(SELECT data FROM event_images);
INSERT INTO site_banners(id,title,image_url,link_url,updated_by)
SELECT gen_random_uuid(),'Banner 114',image_url,'https://example.test',gen_random_uuid() FROM events WHERE demo_seed_key='on-sale';
SQL
sql source_booking <<'SQL'
INSERT INTO bookings(id,user_id,event_id,status,total_amount,booking_time,dataset)
VALUES ('11400000-0000-4000-8000-000000000003','11400000-0000-4000-8000-000000000001',
'10400000-0000-4000-8000-000000000003','CONFIRMED',100000,now(),'DEMO');
INSERT INTO booking_items SELECT gen_random_uuid(),id,'10410000-0000-4000-8000-000000000003',1,100000 FROM bookings;
INSERT INTO issued_tickets(id,booking_id,booking_item_id,ticket_category_id,ordinal,qr_secret)
SELECT gen_random_uuid(),booking_id,id,ticket_category_id,1,gen_random_uuid()::text FROM booking_items;
INSERT INTO sepay_transactions(provider_id,booking_id,transfer_amount,transfer_type,transaction_time,outcome)
SELECT 114,id,total_amount,'in',now(),'MATCHED' FROM bookings;
SQL

expect_failure() {
    if "$@" >/dev/null 2>&1; then echo "Unexpected success: $1 $2" >&2; exit 1; fi
}
root=$(mktemp -d)
mkdir "$root/.eventpass-backup.lock"
expect_failure sh scripts/backup.sh "$root"
rmdir "$root/.eventpass-backup.lock"
expect_failure env EVENTPASS_WRITERS_STOPPED=no sh scripts/backup.sh "$root"
expect_failure env EVENTPASS_BOOKING_DSN=source_user sh scripts/backup.sh "$root"
expect_failure env EVENTPASS_BOOKING_DSN=postgres sh scripts/backup.sh "$root"
PGAPPNAME=drill_busy psql -XqAt -d source_booking -c 'SELECT pg_sleep(4)' >/dev/null &
client=$!
sleep 1
[ "$(sql postgres -c "SELECT count(*) FROM pg_stat_activity WHERE application_name='drill_busy'")" = 1 ]
expect_failure sh scripts/backup.sh "$root"
wait "$client"
echo 'PASS lock, missing stop confirmation, duplicate source and connected client refused'
mkdir "$root/19990101T000000Z"
touch "$root/19990101T000000Z/unrelated"
for i in 1 2 3 4 5 6 7 8; do
    sh scripts/backup.sh "$root" >/dev/null
    if [ "$i" = 1 ]; then
        set -- "$root"/20*T*Z
        first=$1
    fi
    sleep 1
done
[ -f "$root/19990101T000000Z/unrelated" ]
set -- "$root"/20*T*Z
[ "$#" = 7 ] && [ ! -e "$first" ] || exit 1
latest=$7
echo "PASS 8 accelerated backups, newest 7 retained"
sql source_event -c "UPDATE site_branding SET site_name='Changed after backup'"
cp "$latest/booking.dump" /tmp/original.dump
echo broken >> "$latest/booking.dump"
expect_failure sh scripts/restore.sh "$latest"
cp /tmp/original.dump "$latest/booking.dump"
expect_failure env EVENTPASS_RESTORE_CONFIRM=no sh scripts/restore.sh "$latest"
expect_failure env EVENTPASS_RESTORE_BOOKING_DSN=source_booking sh scripts/restore.sh "$latest"
sql "$EVENTPASS_RESTORE_BOOKING_DSN" -c 'CREATE TABLE sentinel(id int)'
expect_failure sh scripts/restore.sh "$latest"
[ "$(sql "$EVENTPASS_RESTORE_USER_DSN" -c "SELECT count(*) FROM pg_tables WHERE schemaname='public'")" = 0 ]
sql "$EVENTPASS_RESTORE_BOOKING_DSN" -c 'DROP TABLE sentinel'
start=$(date +%s)
sh scripts/restore.sh "$latest"
echo "Restore elapsed: $(($(date +%s) - start)) seconds (whole-second clock)"
expect_failure sh scripts/restore.sh "$latest"
echo 'PASS invalid input, nonempty last target, repeat restore refused'
# Compare every column (including bytea and QR secrets), never print the data.
compare_rows() {
    query="SELECT row_to_json(t)::text FROM $2 t ORDER BY 1"
    sql "source_$1" -c "$query" > /tmp/before
    sql "host=drill-target dbname=restore_$1" -c "$query" > /tmp/after
    [ -s /tmp/before ] && cmp -s /tmp/before /tmp/after || { echo "Mismatch: $2"; exit 1; }
}
compare_rows user users
for t in events ticket_categories event_images site_banners; do compare_rows event "$t"; done
for t in bookings booking_items issued_tickets sepay_transactions; do compare_rows booking "$t"; done
[ "$(sql "$EVENTPASS_RESTORE_EVENT_DSN" -c "SELECT site_name FROM site_branding WHERE logo=favicon AND logo=(SELECT data FROM event_images) AND privacy_policy='Privacy 114' AND terms_policy='Terms 114'")" = 'Drill 114' ]
echo 'PASS SQL comparison, images, policies and post-backup change excluded'
