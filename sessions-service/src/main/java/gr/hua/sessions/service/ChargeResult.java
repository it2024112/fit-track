package gr.hua.sessions.service;

import gr.hua.sessions.domain.Charge;

public record ChargeResult(Charge charge, boolean created) { }