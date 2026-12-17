-- Run on db_booking with all writers and schedulers stopped before upgrading to 8.2.
-- Do not infer a prior hold from booking status; resolve each open order first.
DO $$
DECLARE active_count bigint;
BEGIN
    SELECT count(*) INTO active_count FROM bookings
    WHERE status IN ('PENDING', 'RESERVED', 'COMPENSATING');
    IF active_count <> 0 THEN
        RAISE EXCEPTION 'Upgrade blocked: % open bookings require reconciliation', active_count;
    END IF;
END $$;
