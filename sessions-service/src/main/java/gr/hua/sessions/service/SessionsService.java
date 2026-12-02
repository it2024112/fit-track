package gr.hua.sessions.service;

import gr.hua.sessions.domain.Member;
import gr.hua.sessions.repository.ChargeRepository;
import gr.hua.sessions.repository.MemberRepository;
import gr.hua.sessions.repository.RefundRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Η λογική της Sessions Service (κανόνες M1–M5)
@Service
public class SessionsService {

    // M5: κάθε μέλος ξεκινά με 20 συνεδρίες
    public static final int INITIAL_SESSIONS = 20;

    private final MemberRepository members;
    private final ChargeRepository charges;
    private final RefundRepository refunds;

    public SessionsService(MemberRepository members, ChargeRepository charges, RefundRepository refunds) {
        this.members = members;
        this.charges = charges;
        this.refunds = refunds;
    }

    // Υπόλοιπο συνεδριών. Αν δεν έχουμε ξαναδεί το μέλος, έχει 20 (M5)·
    // δεν γράφουμε τίποτα στη βάση, γιατί το GET πρέπει να είναι μόνο ανάγνωση.
    @Transactional(readOnly = true)
    public int getBalance(long memberId) {
        return members.findById(memberId)
                .map(Member::getAvailableSessions)
                .orElse(INITIAL_SESSIONS);
    }
}