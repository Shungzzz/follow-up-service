package org.microservices.followup.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Request to update an existing follow-up task")
public record UpdateFollowUpStatusRequest(

        @Schema(
                description = """
                            Request task status.
                            Must satisfy the task lifecycle rules.
                            Repeating the current status is permitted
                            and does not update the timestamp.
                            Input is trimmed and converted to uppercase.
                        """,
                example = "IN_PROGRESS",
                allowableValues = {
                        "PENDING",
                        "IN_PROGRESS",
                        "COMPLETED",
                        "CANCELLED"
                },
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String status
) {
}
