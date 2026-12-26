package org.microservices.followup;

import org.junit.jupiter.api.Test;
import org.microservices.followup.repository.FollowUpRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(
        classes = FollowUpServiceApplication.class,
        properties = {
                "spring.autoconfigure.exclude="
                +"org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
                "spring.sql.init.mode=never"
        }
)
@AutoConfigureMockMvc
public class FollowUpOpenApiContractTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private FollowUpRepository repository;

    @Test
    void shouldDocumentFollowUpReadOperations() throws Exception{

        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.info.title")
                                .value("Follow-Up Service API")
                )
                .andExpect(
                        jsonPath("$.paths['/follow-ups/health'].get")
                                .exists()
                )
                .andExpect(
                        jsonPath("$.paths['/follow-ups'].get")
                                .exists()
                )
                .andExpect(
                        jsonPath("$.paths['/follow-ups/{id}'].get")
                                .exists()
                )
                .andExpect(
                        jsonPath("$.paths['/follow-ups/{id}'].get.responses['404']")
                                .exists()
                )
                .andExpect(
                        jsonPath("$.paths['/follow-ups'].get.responses['200']"
                                        + ".content['application/json'].schema.type")
                                .value("array")
                )
                .andExpect(
                        jsonPath("$.paths['/follow-ups'].get.responses['200']"
                                + ".content['application/json'].schema.items['$ref']")
                                .value("#/components/schemas/FollowUpTask")
                );
    }

    @Test
    void shouldDocumentIdempotencyHeaderAndCreationResponses() throws Exception{

        String post = "$.paths['/follow-ups'].post";

        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath(post
                        + ".parameters[?(@.name == 'Idempotency-Key'"
                        + " && @.in == 'header'"
                        + " && @.required == true"
                        + " && @.schema.format == 'uuid')]")
                                .isNotEmpty()
                )
                .andExpect(
                        jsonPath(post + ".requestBody.required")
                                .value(true)
                )
                .andExpect(
                        jsonPath(post
                        + ".requestBody.content['application/json']"
                        + ".schema['$ref']")
                                .value("#/components/schemas/CreateFollowUpRequest")
                )
                .andExpect(
                        jsonPath(post + ".responses['201']")
                                .exists()
                )
                .andExpect(
                        jsonPath(post + ".responses['200']")
                                .exists()
                )
                .andExpect(
                        jsonPath(post + ".responses['400']")
                                .exists()
                )
                .andExpect(
                        jsonPath(post + ".responses['409']")
                                .exists()
                )
                .andExpect(
                        jsonPath(post + ".responses['500']")
                                .exists()
                )
                .andExpect(
                        jsonPath(post + ".responses['201'].headers.Location")
                                .exists()
                )
                .andExpect(
                        jsonPath(post + ".responses['200'].headers.Location")
                                .exists()
                )
                .andExpect(
                        jsonPath(post + ".responses['201']"
                                    + ".content['application/json'].schema['$ref']")
                                .value("#/components/schemas/FollowUpTask")
                )
                .andExpect(
                        jsonPath(post + ".responses['200']"
                                + ".content['application/json'].schema['$ref']")
                                .value("#/components/schemas/FollowUpTask")
                );
    }

    @Test
    void shouldDocumentRequestAndResponseSchemas() throws Exception{

        String create = "$.components.schemas.CreateFollowUpRequest";
        String task = "$.components.schemas.FollowUpTask";

        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath(create + ".required")
                                .value(hasItems(
                                        "customerId",
                                        "reason",
                                        "severity",
                                        "recommendedAction"
                                ))
                )
                .andExpect(
                        jsonPath(create + ".properties.customerId.minimum")
                                .value(1)
                )
                .andExpect(
                        jsonPath(create + ".properties.reason.maxLength")
                                .value(500)
                )
                .andExpect(
                        jsonPath(create + ".properties.reason.minLength")
                                .value(1)
                )
                .andExpect(
                        jsonPath(create + ".properties.recommendedAction.maxLength")
                                .value(50)
                )
                .andExpect(
                        jsonPath(create + ".properties.severity.enum")
                                .value(hasItems(
                                        "LOW",
                                        "MEDIUM",
                                        "HIGH"
                                ))
                )
                .andExpect(
                        jsonPath(task + ".properties.taskId")
                                .exists()
                )
                .andExpect(
                        jsonPath(task + ".properties.createdAt")
                                .exists()
                )
                .andExpect(
                        jsonPath(task + ".properties.updatedAt")
                                .exists()
                )
                .andExpect(
                        jsonPath(task + ".properties.idempotencyKey")
                                .doesNotExist()
                );
    }

    @Test
    void shouldDocumentStatusTransitionContract() throws Exception{

        String patch = "$.paths['/follow-ups/{taskId}/status'].patch";

        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath(patch
                                + ".parameters[?(@.name == 'taskId'"
                                + " && @.in == 'path'"
                                + " && @.required == true)]")
                                .isNotEmpty()
                )
                .andExpect(
                        jsonPath(patch
                        + ".requestBody.content['application/json']"
                        + ".schema['$ref']")
                                .value("#/components/schemas/UpdateFollowUpStatusRequest")
                )
                .andExpect(
                        jsonPath( "$.components.schemas.UpdateFollowUpStatusRequest"
                                + ".required")
                                .value(hasItems("status"))
                )
                .andExpect(
                        jsonPath( "$.components.schemas.UpdateFollowUpStatusRequest"
                                + ".properties.status.enum")
                                .value(hasItems(
                                        "PENDING",
                                        "IN_PROGRESS",
                                        "COMPLETED",
                                        "CANCELLED"
                                ))
                )
                .andExpect(
                        jsonPath(patch + ".responses['200']")
                                .exists()
                )
                .andExpect(
                        jsonPath(patch + ".responses['400']")
                                .exists()
                )
                .andExpect(
                        jsonPath(patch + ".responses['404']")
                                .exists()
                )
                .andExpect(
                        jsonPath(patch + ".responses['409']")
                                .exists()
                );
    }

    @Test
    void shouldExposeSwaggerUi() throws Exception{

        mvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());

        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());

        mvc.perform(get("/v3/api-docs/swagger-config"))
                .andExpect(status().isOk());
    }
}
