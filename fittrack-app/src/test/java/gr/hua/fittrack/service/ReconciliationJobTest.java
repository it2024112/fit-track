package gr.hua.fittrack.service;

import gr.hua.fittrack.dto.PendingChargeView;
import gr.hua.fittrack.exception.InsufficientSessionsException;
import gr.hua.fittrack.exception.SessionsOutcomeUnknownException;
import gr.hua.fittrack.exception.SessionsUnavailableException;
import gr.hua.fittrack.port.ChargeResult;
import gr.hua.fittrack.port.SessionsPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Ελέγχει ότι το ReconciliationJob κάνει το σωστό σε κάθε κλάδο του D6.
// Χωρίς Spring, χωρίς Docker: η AppointmentService και η Sessions Service είναι "ψεύτικες" (mocks).
class ReconciliationJobTest {

    private static final String KEY = "key-123";

    private AppointmentService appointments;
    private SessionsPort sessions;
    private ReconciliationJob job;

    @BeforeEach
    void setUp() {
        appointments = mock(AppointmentService.class);
        sessions = mock(SessionsPort.class);
        job = new ReconciliationJob(appointments, sessions, Duration.ofSeconds(30));
    }

    // Ραντεβού σε ΧΡΕΩΣΗ ΣΕ ΕΞΕΛΙΞΗ, με ώρα αύριο ή χθες
    private static PendingChargeView pending(long id, boolean future) {
        LocalDateTime start = future ? LocalDateTime.now().plusDays(1) : LocalDateTime.now().minusDays(1);
        return new PendingChargeView(id, 5, KEY, start);
    }

    private static ChargeResult charge(long appointmentId) {
        return new ChargeResult("ch_1", 5, appointmentId, 19);
    }

    @Test
    void chargeWasFound_confirmsWithoutChargingAgain() {
        when(sessions.findCharge(KEY)).thenReturn(Optional.of(charge(1)));

        job.reconcile(pending(1, true));

        verify(appointments).confirm(1, "ch_1");
        verify(sessions, never()).charge(anyLong(), anyLong(), anyString());   // ΚΑΜΙΑ νέα χρέωση
    }

    @Test
    void chargeNotFoundAndTimePassed_marksFailedWithoutCharging() {
        when(sessions.findCharge(KEY)).thenReturn(Optional.empty());

        job.reconcile(pending(2, false));

        verify(appointments).markFailed(2);
        verify(sessions, never()).charge(anyLong(), anyLong(), anyString());   // δεν χρεώνουμε για ραντεβού που πέρασε
    }

    @Test
    void chargeNotFoundAndFuture_chargesAgainWithSameKeyAndConfirms() {
        when(sessions.findCharge(KEY)).thenReturn(Optional.empty());
        when(sessions.charge(5, 3, KEY)).thenReturn(charge(3));

        job.reconcile(pending(3, true));

        verify(sessions).charge(5, 3, KEY);                                   // το ΙΔΙΟ κλειδί
        verify(appointments).confirm(3, "ch_1");
    }

    @Test
    void chargeNotFoundAndNoSessionsLeft_marksFailed() {
        when(sessions.findCharge(KEY)).thenReturn(Optional.empty());
        when(sessions.charge(5, 4, KEY)).thenThrow(new InsufficientSessionsException("0 συνεδρίες"));

        job.reconcile(pending(4, true));

        verify(appointments).markFailed(4);
        verify(appointments, never()).confirm(anyLong(), anyString());
    }

    @Test
    void chargeStillUnknown_leavesItForNextCycle() {
        when(sessions.findCharge(KEY)).thenReturn(Optional.empty());
        when(sessions.charge(5, 5, KEY)).thenThrow(new SessionsOutcomeUnknownException("timeout", null));

        job.reconcile(pending(5, true));

        verify(appointments, never()).confirm(anyLong(), anyString());        // καμία αλλαγή:
        verify(appointments, never()).markFailed(anyLong());                  // μένει ΧΡΕΩΣΗ ΣΕ ΕΞΕΛΙΞΗ
    }

    @Test
    void serviceDown_changesNothing() {
        when(sessions.findCharge(KEY)).thenThrow(new SessionsUnavailableException("503", null));

        job.reconcile(pending(6, true));

        verify(sessions, never()).charge(anyLong(), anyLong(), anyString());
        verify(appointments, never()).confirm(anyLong(), anyString());
        verify(appointments, never()).markFailed(anyLong());
    }

    @Test
    void errorInOneAppointmentDoesNotStopTheOthers() {
        when(appointments.findPendingCharges(any())).thenReturn(List.of(pending(7, true), pending(8, true)));
        when(sessions.findCharge(KEY))
                .thenThrow(new IllegalStateException("απρόσμενο"))                // 1ο ραντεβού: σφάλμα
                .thenReturn(Optional.of(charge(8)));                               // 2ο: βρέθηκε

        job.run();

        verify(appointments).confirm(8, "ch_1");                                 // το 2ο λύθηκε κανονικά
    }
}