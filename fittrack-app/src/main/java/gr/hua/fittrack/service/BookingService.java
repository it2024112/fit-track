package gr.hua.fittrack.service;

import gr.hua.fittrack.dto.AppointmentView;
import org.springframework.stereotype.Service;

// Κράτηση ραντεβού από χρήστη (FR5).
@Service
public class BookingService {

    // Κλείνει την ώρα για τον χρήστη. Πετάει:
    // NotFoundException, BusinessRuleException (SLOT_IN_PAST, ACTIVE_LIMIT_REACHED, SLOT_TAKEN),
    // SessionsUnavailableException (η Sessions Service δεν απαντά).
    public AppointmentView book(String userEmail, long slotId) {
        throw new UnsupportedOperationException("Δεν έχει υλοποιηθεί ακόμα");
    }
}