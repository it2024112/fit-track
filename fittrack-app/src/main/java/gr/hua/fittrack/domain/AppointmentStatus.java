package gr.hua.fittrack.domain;

import java.util.Set;

// Οι καταστάσεις ενός ραντεβού
public enum AppointmentStatus {
    PENDING,              // ΣΕ ΑΝΑΜΟΝΗ
    CHARGE_IN_PROGRESS,   // ΧΡΕΩΣΗ ΣΕ ΕΞΕΛΙΞΗ
    CONFIRMED,            // ΕΠΙΒΕΒΑΙΩΜΕΝΟ
    CHARGE_FAILED,        // ΑΠΟΤΥΧΙΑ ΧΡΕΩΣΗΣ
    CANCELLED;            // ΑΚΥΡΩΜΕΝΟ

    // Οι καταστάσεις που μετράνε ως "ενεργό" ραντεβού (R1, R11)
    public static final Set<AppointmentStatus> ACTIVE =
            Set.of(PENDING, CHARGE_IN_PROGRESS, CONFIRMED);
}