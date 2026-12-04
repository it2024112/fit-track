package gr.hua.sessions.api;

import gr.hua.sessions.domain.Refund;

public record RefundResponse(String refundId, String chargeId, String status, int remainingSessions) {

    public static RefundResponse from(Refund r) {
        return new RefundResponse(r.getRefundId(), r.getChargeId(), "COMPLETED", r.getRemainingSessions());
    }
}