package org.microservices.followup.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description =  "Request to create a customer follow-up task")
public record CreateFollowUpRequest(
        @Schema(
                description = "Existing customer ID",
                example = "3",
                minimum = "1",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        Long customerId,

        @Schema(
                description = "Non blank reason for the follow-up",
                example = "Verify customer information",
                minLength = 1,
                maxLength = 500,
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String reason,

        @Schema(
                description = """
                            Severity level. Input is trimmed
                            and converted to uppercase
                        """,
                example = "MEDIUM",
                allowableValues = {
                        "LOW",
                        "MEDIUM",
                        "HIGH"
                },
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String severity,

        @Schema(
                description = "Non blank recommended follow-up action",
                example = "CONTACT_CUSTOMER",
                minLength = 1,
                maxLength = 50,
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String recommendedAction
) {}
