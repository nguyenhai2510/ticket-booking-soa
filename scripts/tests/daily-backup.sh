#!/bin/sh
# Run from project root. Mock Docker to avoid stopping any real application.
set -eu
export EVENTPASS_BACKUP_ROOT=$(mktemp -d)
cp scripts/daily-backup.sh "$EVENTPASS_BACKUP_ROOT/daily.sh"
cd "$EVENTPASS_BACKUP_ROOT"
mkdir scripts
touch scripts/backup.sh .pgpass.migration .env.migration.local
cat >docker <<'MOCK'
#!/bin/sh
echo "$*" >>calls
case "$*" in
    'compose '*' ps '*)
        if [ ! -f stopped ]; then
            printf '%s\n' api-gateway booking-service event-service user-service
        fi ;;
    'compose '*' stop '*'booking-service'*) touch stopped ;;
    'compose '*' start '*) rm -f stopped ;;
    'run '*) test -f stopped || exit 2; exit "$DUMP_RESULT" ;;
esac
MOCK
chmod +x docker
export PATH="$PWD:$PATH"
for result in 0 17; do
    actual=0
    DUMP_RESULT=$result sh daily.sh || actual=$?
    [ "$actual" = "$result" ]
    [ ! -f stopped ]
done
touch stopped
if DUMP_RESULT=0 sh daily.sh 2>/dev/null; then exit 1; fi
[ "$(grep -c '^run ' calls)" = 2 ]
[ "$(grep -c ' start ' calls)" = 2 ]
echo 'PASS mock scheduler success, dump failure with restart and inactive stack refusal'
