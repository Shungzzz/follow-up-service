package org.microservices.followup.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Follow-Up Service API",
                version = "1.0.0",
                description = """
                            REST API for retrieving, creating and updating
                            customer follow-up tasks.
                            
                            Task creation supports idempotency to
                            prevent duplicate writes.
                        """
        )
)
public class OpenApiConfig {
}
