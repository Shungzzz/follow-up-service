package org.microservices.followup.dto;

import org.microservices.followup.model.FollowUpTask;

public record FollowUpCreateResult(
        FollowUpTask task,
        boolean created
) {
}
