package gr.hua.sessions.api;

import gr.hua.sessions.domain.Charge;

public record ChargeResponse(String chargeId, long memberId, long appointmentId,
                             String status, int remainingSessions) {

    public static ChargeResponse from(Charge c) {
        return new ChargeResponse(c.getChargeId(), c.getMemberId(), c.getAppointmentId(),
                c.getStatus(), c.getRemainingSessions());
    }
}