package org.microservices.followup;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.microservices.followup.dto.CreateFollowUpRequest;
import org.microservices.followup.dto.FollowUpCreateResult;
import org.microservices.followup.dto.UpdateFollowUpStatusRequest;
import org.microservices.followup.model.FollowUpTask;
import org.microservices.followup.service.FollowUpService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/follow-ups")
@Tag(
        name = "Follow-Up Tasks",
        description = "Follow-up retrieval, idempotency creation and status updates"
)
public class FollowUpController {

    private final FollowUpService followUpService;

    public FollowUpController(FollowUpService followUpService) {
        this.followUpService = followUpService;
    }

    @Operation(
            summary = "Check Follow-Up Service health",
            operationId = "getFollowUpHealth",
            description = """
                        Confirms that the HTTP service is responding.
                        This endpoint does not check database connectivity.
                    """
    )
    @ApiResponse(
            responseCode = "200",
            description = "Service is responding",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = Map.class),
                    examples = @ExampleObject(
                            value = """
                                        {
                                            "service":"follow-up-service",
                                            "status":"UP"
                                        }
                                    """
                    )
            )
    )
    @GetMapping("/health")
    public Map<String, String> health(){

        return Map.of(
                "service", "follow-up-service",
                "status","UP"
        );
    }

    @Operation(
            summary = "Retrive recent follow-up tasks",
            operationId = "listFollowUps",
            description = """
                        Returns up to 10 tasks ordered by
                        descending task ID.
                        Returns an empty array when no tasks exist.
                    """
    )
    @ApiResponse(
            responseCode = "200",
            description = "Recent follow-up tasks",
            content = @Content(
                    mediaType = "application/json",
                    array = @ArraySchema(
                            schema = @Schema(
                                    implementation = FollowUpTask.class
                            )
                    )
            )
    )
    @GetMapping
    public ResponseEntity<List<FollowUpTask>> getAllFollowUps(){
        return ResponseEntity.ok(followUpService.getAllFollowUps());
    }

    @Operation(
            summary = "Retrieve a follow-up task by ID",
            operationId = "getFollowUpByID"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Follow-up task found",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(
                            implementation = FollowUpTask.class
                    )
            )
    )
    @ApiResponse(
            responseCode = "400",
            description = "ID is not a valid integer",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(type = "object")
            )
    )
    @ApiResponse(
            responseCode = "404",
            description = "Follow-up task not found; empty body",
            content = @Content
    )
    @GetMapping("/{id}")
    public ResponseEntity<FollowUpTask> getFollowUpById(
            @Parameter(
                    description = "Follow-up task ID, not customer ID",
                    example = "22",
                    required = true
            )
            @PathVariable("id") Integer id){

        return followUpService.getFollowUpById(id)
                .map(ResponseEntity::ok)
                .orElseGet(()->
                        ResponseEntity.notFound().build()
                );
    }

    @Operation(
            summary = "Create an idempotent follow-up task",
            operationId = "createFollowUp",
            description = """
                        Creates a PENDING follow-up task.
                        A new valid Idempotency-Key creates a task and returns HTTP 201.
                        Reusing the original key with an equivalent payload returns the
                        existing or newly created task.
                    """
    )
    @ApiResponse(
            responseCode = "201",
            description = "New follow-up task created",
            headers = @Header(
                    name = "Location",
                    description = "Relative URI of the created task",
                    schema = @Schema(
                            type = "string",
                            example = "/follow-ups/22"
                    )
            ),
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(
                            implementation = FollowUpTask.class
                    )
            )
    )
    @ApiResponse(
            responseCode = "200",
            description = "Idempotent replay; existing task returned",
            headers = @Header(
                    name = "Location",
                    description = "Relative URI of the existing task",
                    schema = @Schema(
                            type = "string",
                            example = "/follow-ups/22"
                    )
            ),
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(
                            implementation = FollowUpTask.class
                    )
            )
    )
    @ApiResponse(
            responseCode = "400",
            description = """
                        Missing or invalid idempotency key,
                        malformed JSON or invalid request fields.
                        Service validation returns an error message.
                        Framework-generated errors may have another shape.
                    """,
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(type = "object"),
                    examples = @ExampleObject(
                            value = """
                                        {
                                            "error":"Idempotency-Key must be a valid UUID."
                                        }
                                    """
                    )
            )
    )
    @ApiResponse(
            responseCode = "409",
            description = "Idempotency key already used with a different request",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(type = "object")
            )
    )
    @ApiResponse(
            responseCode = "500",
            description = """
                        Unexpected server or database failure.
                        Currently includes unhandled foreign-key
                        violations for non existent customers.
                    """,
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(type = "object")
            )
    )
    @PostMapping
    public ResponseEntity<FollowUpTask> createFollowUp(
            @Parameter(
                    name = "Idempotency-Key",
                    in = ParameterIn.HEADER,
                    description = """
                                Unique UUID identifying a logical creation
                                operation. Reuse the key only when
                                retrying the original request.
                            """,
                    required = true,
                    schema = @Schema(
                            type = "string",
                            format = "uuid",
                            examples = "550e8400-e29b-41d4-a716-446655440000"
                    )
            )
            @RequestHeader("Idempotency-Key")
            String idempotencyKey,
            @RequestBody
            CreateFollowUpRequest request){

        FollowUpCreateResult result=
                followUpService.createFollowUp(
                        request,
                        idempotencyKey
                );

        FollowUpTask task = result.task();

        URI endpoint= URI.create("/follow-ups/" + task.taskId());

        if (result.created()){
            return ResponseEntity.created(endpoint).body(task);
        }

        return ResponseEntity.ok()
                .location(endpoint)
                .body(task);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>>
    handlesInvalidRequest(IllegalArgumentException ex){

        return ResponseEntity.badRequest()
                .body(Map.of(
                        "error", ex.getMessage()
                ));
    }

    @Operation(
            summary = "Update a follow-up task status",
            operationId = "updateFollowUpStatus",
            description = """
                        Permitted transitions:
                        
                        PENDING -> IN_PROGRESS or CANCELLED
                        IN_PROGRESS -> COMPLETED or CANCELLED
                        COMPLETED and CANCELLED are terminal states.
                        
                        Repeating the current status returns the unchanged task.
                        
                        Invalid transitions or conflicting concurrent
                        changes return HTTP 409.
                    """
    )
    @ApiResponse(
            responseCode = "200",
            description = "Updated or unchnaged follow-up task",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(
                            implementation = FollowUpTask.class
                    )
            )
    )
    @ApiResponse(
            responseCode = "400",
            description = "Invalid task ID, missing status or invalid status",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(type = "object")
            )
    )
    @ApiResponse(
            responseCode = "404",
            description = "Follow-up task not found",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(type = "object")
            )
    )
    @ApiResponse(
            responseCode = "409",
            description = "Invalid status transition or concurrent change",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(type = "object")
            )
    )
    @PatchMapping("/{taskId}/status")
    public FollowUpTask updateFollowUpStatus(

            @Parameter(
                    description = "Existing follow-up task ID",
                    required = true,
                    schema = @Schema(
                            type = "integer",
                            minimum = "1",
                            example = "22"
                    )
            )
            @PathVariable("taskId") Integer taskId,
            @RequestBody
            UpdateFollowUpStatusRequest request
    ){

        return followUpService.updateFollowStatus(
                taskId,
                request
        );
    }
}
