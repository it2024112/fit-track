# Βάση δεδομένων

Εδώ γράφουμε πώς τρέχει η βάση του FitTrack, ποιους πίνακες έχει, πώς συνδέονται μεταξύ τους και ποιοι περιορισμοί (constraints) κρατάνε τα δεδομένα σωστά. Από αυτό το αρχείο φτιάξαμε το ERD (διάγραμμα D4).

## 1. Ποια βάση και πώς τρέχει

- Χρησιμοποιούμε **PostgreSQL**, σε **δικό της container**, ξεχωριστά από την εφαρμογή.
- Η εφαρμογή συνδέεται σε αυτήν μέσω δικτύου (JDBC, port 5432). Μέσα στο Docker Compose τη βρίσκει με το όνομά της και όχι με IP: `jdbc:postgresql://fittrack-db:5432/fittrack`. Το URL το διαβάζουμε από τις ρυθμίσεις.
- Από τη Java μιλάμε με τη βάση μέσω JPA / Hibernate (Spring Data JPA repositories). Έτσι δεν γράφουμε SQL με το χέρι για τα απλά πράγματα.
- **Γιατί όχι H2:** η H2 τρέχει μέσα στην ίδια την εφαρμογή. Η εκφώνηση τη δέχεται μόνο για τα βασικά, όχι για «remote DB».
- **Κωδικοί:** το username και το password της βάσης τα διαβάζουμε από το `.env`, που δεν ανεβαίνει στο GitHub.

## 2. Τα containers

| Container | Τι είναι | Port |
|---|---|---|
| `fittrack-app` | Η εφαρμογή μας (Spring Boot) | 8080 |
| `fittrack-db` | Η PostgreSQL του FitTrack | 5432 |
| `sessions-service` | Η mock εξωτερική υπηρεσία | 8081 |
| `sessions-db` | Η PostgreSQL της Sessions Service (ξεχωριστή) | μόνο εσωτερικά |

Στη Φάση 2 θα μπουν και το MinIO (Α4) και ο Nginx (Α5). Όλα ξεκινάνε μαζί με `docker compose up`.

**Ποιος βλέπει ποια βάση:** το FitTrack βλέπει **μόνο** τη `fittrack-db`. Τις συνεδρίες τις έχει η Sessions Service στη δική της βάση, και εμείς τις μαθαίνουμε μόνο μέσα από το API της.

## 3. Πίνακες

### `users`: χρήστες και trainers
| Πεδίο | Τύπος | Σημειώσεις |
|---|---|---|
| id | bigint | **PK** |
| email | varchar | **UNIQUE**, NOT NULL (R10) |
| password_hash | varchar | NOT NULL. Κρατάμε μόνο το hash, ποτέ τον κωδικό |
| full_name | varchar | NOT NULL |
| role | varchar | NOT NULL: `USER` ή `TRAINER` |
| goal | varchar | Προαιρετικό: `WEIGHT_LOSS`, `STRENGTH`, `ENDURANCE`, `GENERAL_FITNESS` |
| goal_description | text | Προαιρετικό |
| created_at | timestamp | NOT NULL |

Χρήστες και trainers είναι στον ίδιο πίνακα. Τους ξεχωρίζει η στήλη `role`.

### `trainer_profiles`: επιπλέον στοιχεία για τους trainers
| Πεδίο | Τύπος | Σημειώσεις |
|---|---|---|
| user_id | bigint | **PK** και **FK → users.id** (1 προς 1, μόνο για trainers) |
| specialty | varchar | NOT NULL. Με αυτό γίνεται η αναζήτηση (FR1) |
| bio | text | Προαιρετικό |

### `slots`: οι ελεύθερες ώρες των trainers
| Πεδίο | Τύπος | Σημειώσεις |
|---|---|---|
| id | bigint | **PK** |
| trainer_id | bigint | **FK → users.id**, NOT NULL |
| start_time | timestamp | NOT NULL. Τελειώνει 60 λεπτά μετά (R3) |
| status | varchar | NOT NULL: `AVAILABLE` ή `BOOKED` |
| created_at | timestamp | NOT NULL |

Constraint: **UNIQUE (trainer_id, start_time)**, δηλαδή ο ίδιος trainer δεν μπορεί να έχει δύο ώρες που ξεκινάνε την ίδια στιγμή. Ότι οι ώρες δεν πέφτουν η μία πάνω στην άλλη (R3) το ελέγχουμε επιπλέον στον κώδικα, όταν ο trainer φτιάχνει μια ώρα. Δεν βάλαμε πιο σύνθετο constraint στη βάση γι' αυτό, γιατί ώρες φτιάχνει μόνο ο ίδιος ο trainer για τον εαυτό του.

### `appointments`: τα ραντεβού
| Πεδίο | Τύπος | Σημειώσεις |
|---|---|---|
| id | bigint | **PK** |
| user_id | bigint | **FK → users.id**, NOT NULL (ποιος το έκλεισε) |
| slot_id | bigint | **FK → slots.id**, NOT NULL |
| status | varchar | NOT NULL: `PENDING`, `CHARGE_IN_PROGRESS`, `CONFIRMED`, `CHARGE_FAILED`, `CANCELLED` |
| trainer_notes | text | Προαιρετικό. Οι σημειώσεις του trainer (FR15) |
| charge_idempotency_key | varchar | **UNIQUE**, προαιρετικό. Το κλειδί που στέλνουμε στη χρέωση |
| charge_id | varchar | Προαιρετικό. Το id της χρέωσης που μας δίνει η Sessions Service |
| refund_status | varchar | NOT NULL: `NONE`, `PENDING`, `COMPLETED` |
| refund_idempotency_key | varchar | **UNIQUE**, προαιρετικό. Το κλειδί που στέλνουμε στην επιστροφή |
| created_at / updated_at | timestamp | NOT NULL |

Τι σημαίνει κάθε κωδικός (στα ελληνικά, όπως στο `use-cases.md`):

| Κωδικός | Κατάσταση |
|---|---|
| `PENDING` | ΣΕ ΑΝΑΜΟΝΗ |
| `CHARGE_IN_PROGRESS` | ΧΡΕΩΣΗ ΣΕ ΕΞΕΛΙΞΗ |
| `CONFIRMED` | ΕΠΙΒΕΒΑΙΩΜΕΝΟ |
| `CHARGE_FAILED` | ΑΠΟΤΥΧΙΑ ΧΡΕΩΣΗΣ |
| `CANCELLED` | ΑΚΥΡΩΜΕΝΟ |

Τα δύο idempotency keys τα κρατάμε στη βάση. Έτσι, αν χρειαστεί να ξαναστείλουμε μια χρέωση ή μια επιστροφή (π.χ. μετά από timeout ή restart), στέλνουμε σίγουρα το ίδιο κλειδί με την πρώτη φορά.

**Πώς η βάση σταματάει δύο κρατήσεις στην ίδια ώρα (R4, R11)**

Βάζουμε στην PostgreSQL ένα «μερικό» μοναδικό index:

```sql
CREATE UNIQUE INDEX ux_appointment_active_slot
  ON appointments (slot_id)
  WHERE status IN ('PENDING', 'CHARGE_IN_PROGRESS', 'CONFIRMED');
```

Το index λέει: για κάθε ώρα μπορεί να υπάρχει **το πολύ 1 ενεργό** ραντεβού (ΣΕ ΑΝΑΜΟΝΗ, ΧΡΕΩΣΗ ΣΕ ΕΞΕΛΙΞΗ ή ΕΠΙΒΕΒΑΙΩΜΕΝΟ). Αν δύο χρήστες πατήσουν ταυτόχρονα, η βάση κρατάει μόνο το πρώτο ραντεβού. Το δεύτερο σκάει με λάθος μοναδικότητας, και ο χρήστης παίρνει μήνυμα ότι η ώρα δεν είναι διαθέσιμη (409 στο REST API).

Τα ραντεβού που έγιναν `CANCELLED` ή `CHARGE_FAILED` δεν μετράνε στο index. Έτσι η ώρα μπορεί να κλειστεί ξανά, και παράλληλα κρατάμε το ιστορικό.

### `progress_entries`: η πρόοδος του χρήστη
| Πεδίο | Τύπος | Σημειώσεις |
|---|---|---|
| id | bigint | **PK** |
| user_id | bigint | **FK → users.id**, NOT NULL |
| entry_date | date | NOT NULL |
| weight_kg | numeric(5,2) | NOT NULL. CHECK > 0 (δεν δεχόμαστε 0 ή αρνητικό βάρος) |
| note | text | Προαιρετικό |

### `training_plans`: τα πλάνα προπόνησης
| Πεδίο | Τύπος | Σημειώσεις |
|---|---|---|
| id | bigint | **PK** |
| trainer_id | bigint | **FK → users.id**, NOT NULL (ποιος το ανέβασε) |
| user_id | bigint | **FK → users.id**, NOT NULL (για ποιον είναι) |
| file_name | varchar | NOT NULL. Το όνομα που είχε το αρχείο |
| object_key | varchar | **UNIQUE**, NOT NULL. Πού είναι αποθηκευμένο στο MinIO (Α4) |
| uploaded_at | timestamp | NOT NULL |

Το ίδιο το αρχείο δεν μπαίνει στη βάση. Στη βάση κρατάμε μόνο πού βρίσκεται.

## 4. Πώς συνδέονται οι πίνακες

| Σχέση | Τύπος |
|---|---|
| Trainer → trainer_profile | 1 προς 1 |
| Trainer → slots | 1 προς πολλά |
| Slot → appointments | 1 προς πολλά (ιστορικό), αλλά το πολύ **1 ενεργό** κάθε στιγμή (R11) |
| Χρήστης → appointments | 1 προς πολλά |
| Χρήστης → progress_entries | 1 προς πολλά |
| Trainer → training_plans (που ανέβασε) | 1 προς πολλά |
| Χρήστης → training_plans (που πήρε) | 1 προς πολλά |

## 5. Η συναλλαγή της κράτησης

Η κράτηση γίνεται σε **μία** συναλλαγή (`@Transactional`) με αυτή τη σειρά:

1. Κλειδώνουμε τη γραμμή του χρήστη (`SELECT … FROM users WHERE id = ? FOR UPDATE`, στο JPA `@Lock(PESSIMISTIC_WRITE)`). Αν ο ίδιος χρήστης στείλει δύο κρατήσεις μαζί, η δεύτερη περιμένει να τελειώσει η πρώτη.
2. Ξαναελέγχουμε ότι η ώρα δεν πέρασε (R2) και ότι δεν έχει ήδη 20 ενεργά (R1).
3. Φτιάχνουμε το ραντεβού σε `PENDING`. Το index από πάνω εγγυάται ότι δεν υπάρχει άλλο ενεργό στην ίδια ώρα.
4. Αλλάζουμε την ώρα από `AVAILABLE` σε `BOOKED`.

Τα βήματα 3 και 4 είναι οι **δύο αλλαγές** που πρέπει να γίνουν μαζί. Αν κάτι αποτύχει στη μέση (π.χ. σκάσει το constraint ή πέσει η βάση), γίνεται **rollback** και δεν μένει τίποτα μισό. Στη Φάση 2 θα το δείξουμε με ένα test που προκαλεί επίτηδες αποτυχία.

Το ίδιο ισχύει και ανάποδα: όταν ένα ραντεβού γίνεται `CANCELLED` ή `CHARGE_FAILED`, η αλλαγή του ραντεβού και η επιστροφή της ώρας σε `AVAILABLE` γίνονται στην ίδια συναλλαγή.

**Τι γίνεται πριν τη συναλλαγή:** πριν ανοίξει, ελέγχουμε μία φορά τα R1 και R2 και καλούμε το `GET /balance` της Sessions Service. Το κάνουμε έξω από τη συναλλαγή, για να μην κρατάει η βάση ανοιχτή συναλλαγή όσο περιμένουμε απάντηση από το δίκτυο.

**Τι ΔΕΝ καλύπτει η συναλλαγή:** καλύπτει μόνο τη δική μας βάση. Αν γίνει rollback στο FitTrack, μια χρέωση που έχει ήδη γίνει στη Sessions Service δεν ακυρώνεται μόνη της. Γι' αυτό έχουμε:
- τις καταστάσεις `CHARGE_IN_PROGRESS` και `CHARGE_FAILED`
- το idempotency key, ώστε να μη χρεώσουμε δύο φορές
- την επιστροφή συνεδρίας, ως ξεχωριστή ενέργεια που «αναιρεί» τη χρέωση

## 6. Τι μένει για τη Φάση 2

- Πώς ακριβώς θα κρατάμε idempotency keys και για τα αιτήματα που έρχονται στο δικό μας API (Α2).
- Seed data για το demo: trainers με ειδικότητες, ώρες και χρήστες.
