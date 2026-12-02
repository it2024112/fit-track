-- V2: αρχικά δεδομένα για demo και tests
-- Κοινός κωδικός για όλους τους λογαριασμούς: demo1234 (αποθηκεύεται ως hash BCrypt)

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 3 trainers και 2 χρήστες
INSERT INTO users (email, password_hash, full_name, role, goal, goal_description) VALUES
                                                                                      ('nikos.trainer@fittrack.test',  crypt('demo1234', gen_salt('bf', 10)), 'Νίκος Παπαδόπουλος', 'TRAINER', NULL, NULL),
                                                                                      ('eleni.trainer@fittrack.test',  crypt('demo1234', gen_salt('bf', 10)), 'Ελένη Γεωργίου',     'TRAINER', NULL, NULL),
                                                                                      ('kostas.trainer@fittrack.test', crypt('demo1234', gen_salt('bf', 10)), 'Κώστας Ιωάννου',     'TRAINER', NULL, NULL),
                                                                                      ('maria@fittrack.test',          crypt('demo1234', gen_salt('bf', 10)), 'Μαρία Κωνσταντίνου', 'USER', 'WEIGHT_LOSS', 'Θέλω να χάσω 5 κιλά μέχρι το καλοκαίρι'),
                                                                                      ('giorgos@fittrack.test',        crypt('demo1234', gen_salt('bf', 10)), 'Γιώργος Αντωνίου',   'USER', 'STRENGTH',    'Θέλω να δυναμώσω για να ξεκινήσω βάρη');

-- Προφίλ των trainers (ειδικότητα και σύντομο βιογραφικό)
INSERT INTO trainer_profiles (user_id, specialty, bio)
SELECT id, 'Ενδυνάμωση', 'Πιστοποιημένος γυμναστής με 8 χρόνια εμπειρία σε προπόνηση με βάρη.'
FROM users WHERE email = 'nikos.trainer@fittrack.test';

INSERT INTO trainer_profiles (user_id, specialty, bio)
SELECT id, 'Αντοχή', 'Προπονήτρια τρεξίματος και κυκλικής προπόνησης.'
FROM users WHERE email = 'eleni.trainer@fittrack.test';

INSERT INTO trainer_profiles (user_id, specialty, bio)
SELECT id, 'Απώλεια βάρους', 'Συνδυάζει προπόνηση και συμβουλές καθημερινής δραστηριότητας.'
FROM users WHERE email = 'kostas.trainer@fittrack.test';

-- Slots: για κάθε trainer, τις επόμενες 7 μέρες στις 09:00, 11:00 και 17:00
-- Οι ώρες υπολογίζονται από τη στιγμή που τρέχει το seed, ώστε να είναι πάντα μελλοντικές (R2)
INSERT INTO slots (trainer_id, start_time, status)
SELECT u.id,
       date_trunc('day', now()) + d * interval '1 day' + h * interval '1 hour',
    'AVAILABLE'
FROM users u
    CROSS JOIN generate_series(1, 7) AS d
    CROSS JOIN (VALUES (9), (11), (17)) AS hours(h)
WHERE u.role = 'TRAINER';