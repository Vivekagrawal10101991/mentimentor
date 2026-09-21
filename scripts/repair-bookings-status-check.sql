-- Repair stale Hibernate CHECK on bookings.status.
-- Old local DBs allowed PENDING/CONFIRMED/ACTIVE/COMPLETED/REJECTED and rejected
-- payment_pending from BookingStatus, which broke POST /bookings.
--
-- Safe to re-run. App also repairs this on startup via BookingStatusCheckConstraintRepair.

ALTER TABLE bookings DROP CONSTRAINT IF EXISTS bookings_status_check;

ALTER TABLE bookings ADD CONSTRAINT bookings_status_check CHECK (
  (status)::text = ANY (ARRAY[
    'created'::text,
    'payment_pending'::text,
    'confirmed'::text,
    'started'::text,
    'completed'::text,
    'cancelled'::text,
    'failed'::text,
    'mentor_no_show'::text,
    'mentee_no_show'::text
  ])
);
