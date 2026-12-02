-- Πίνακες της Sessions Service

-- Μέλη και υπόλοιπο συνεδριών.
-- Ένα μέλος καταχωρείται εδώ την πρώτη φορά που χρεώνεται (M5: ξεκινά με 20).
CREATE TABLE members (
                         member_id          BIGINT       PRIMARY KEY,
                         available_sessions INT          NOT NULL CHECK (available_sessions >= 0),
                         created_at         TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Χρεώσεις. Το idempotency_key είναι μοναδικό (M2):
-- δεύτερο αίτημα με το ίδιο κλειδί δεν μπορεί να γράψει δεύτερη χρέωση.
CREATE TABLE charges (
                         charge_id          VARCHAR(40)  PRIMARY KEY,
                         idempotency_key    VARCHAR(100) NOT NULL UNIQUE,
                         member_id          BIGINT       NOT NULL REFERENCES members (member_id),
                         appointment_id     BIGINT       NOT NULL,
                         status             VARCHAR(20)  NOT NULL,
                         remaining_sessions INT          NOT NULL,
                         created_at         TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Επιστροφές. Το charge_id είναι μοναδικό (M3: μία επιστροφή ανά χρέωση).
CREATE TABLE refunds (
                         refund_id          VARCHAR(40)  PRIMARY KEY,
                         charge_id          VARCHAR(40)  NOT NULL UNIQUE REFERENCES charges (charge_id),
                         idempotency_key    VARCHAR(100) NOT NULL UNIQUE,
                         remaining_sessions INT          NOT NULL,
                         created_at         TIMESTAMPTZ  NOT NULL DEFAULT now()
);