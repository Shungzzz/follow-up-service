package org.microservices.followup.dto;

public record CreateFollowUpRequest(
        Long customerId,
        String reason,
        String severity,
        String recommendedAction
) {}
