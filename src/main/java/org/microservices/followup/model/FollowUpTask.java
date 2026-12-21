package org.microservices.followup.model;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "A persisted customer follow-up task")
public record FollowUpTask(

        @Schema(
                description = "Unique follow-up task ID",
                example = "22",
                accessMode = Schema.AccessMode.READ_ONLY
        )
        Integer taskId,

        @Schema(
                description = "Associated customer ID",
                example = "3"
        )
        Long customerId,

        @Schema(
                example = "Verify customer information"
        )
        String reason,

        @Schema(
                example = "MEDIUM",
                allowableValues = {
                        "LOW",
                        "MEDIUM",
                        "HIGH"
                }
        )
        String severity,

        @Schema(example = "CONTACT_CUSTOMER")
        String recommendedAction,

        @Schema(
                example = "PENDING",
                allowableValues = {
                        "PENDING",
                        "IN_PROGRESS",
                        "COMPLETED",
                        "CANCELLED"
                }
        )
        String status,

        @Schema(
                description = "Task creation time without a timezone offset",
                type = "string",
                format = "local-date-time",
                example = "2026-12-15T09:30:00",
                nullable = true
        )
        LocalDateTime createdAt,

        @Schema(
                description = "Last updated time without a timezone offset",
                type = "string",
                format = "local-date-time",
                example = "2026-12-15T09:30:00",
                nullable = true
        )
        LocalDateTime updatedAt
) {}
