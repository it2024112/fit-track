package gr.hua.fittrack.exception;

// Οι κωδικοί των επιχειρησιακών κανόνων που μπορεί να παραβιαστούν.
// Ο κωδικός εμφανίζεται στο πεδίο "error" της απάντησης του API.
public enum BusinessError {
    SLOT_IN_PAST,                 // R2: η ώρα έχει περάσει
    ACTIVE_LIMIT_REACHED,         // R1: ήδη 20 ενεργά ραντεβού
    SLOT_TAKEN,                   // R4: η ώρα δεν είναι πια ελεύθερη
    SLOT_OVERLAP,                 // R3: επικαλύπτεται με άλλη ώρα του trainer
    SLOT_HAS_ACTIVE_APPOINTMENT,  // FR10: δεν σβήνεται ώρα με ενεργό ραντεβού
    APPOINTMENT_IN_PAST,          // R6: δεν γίνεται αποδοχή ραντεβού που πέρασε
    INVALID_STATE,                // η ενέργεια δεν επιτρέπεται στην τωρινή κατάσταση
    INSUFFICIENT_SESSIONS,        // R5: ο χρήστης δεν έχει συνεδρίες
    IDEMPOTENCY_KEY_CONFLICT      // Α2: το ίδιο κλειδί στάλθηκε για άλλη κράτηση
}