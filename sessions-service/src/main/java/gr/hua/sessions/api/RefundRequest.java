package gr.hua.sessions.api;

import jakarta.validation.constraints.NotBlank;

public record RefundRequest(@NotBlank String chargeId) { }