package cl.udec.cocinavecina.dto;

import cl.udec.cocinavecina.model.AccountStatus;

import java.time.Instant;

public record AccountDeletionView(
    AccountStatus status,
    Instant requestedAt,
    String message
) {
}
