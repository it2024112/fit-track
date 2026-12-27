-- V3: κλειδί idempotency για την κράτηση (Α2)
-- Αν ο χρήστης στείλει το ίδιο αίτημα κράτησης δύο φορές (διπλό κλικ, retry),
-- το ίδιο κλειδί βρίσκει την πρώτη κράτηση και δεν γίνεται δεύτερη.
-- Το UNIQUE το εξασφαλίζει και όταν τα δύο αιτήματα έρθουν ταυτόχρονα.
ALTER TABLE appointments ADD COLUMN booking_idempotency_key VARCHAR(255);
ALTER TABLE appointments ADD CONSTRAINT uk_appointments_booking_key UNIQUE (booking_idempotency_key);