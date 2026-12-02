package gr.hua.sessions.service;

import gr.hua.sessions.domain.Refund;

public record RefundResult(Refund refund, boolean created) { }