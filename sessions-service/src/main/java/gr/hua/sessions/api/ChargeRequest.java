package gr.hua.sessions.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ChargeRequest(
        @NotNull @Positive Long memberId,
        @NotNull @Positive Long appointmentId) { }