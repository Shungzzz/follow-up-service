package org.microservices.followup;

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
public class FollowUpController {

    private final FollowUpService followUpService;

    public FollowUpController(FollowUpService followUpService) {
        this.followUpService = followUpService;
    }

    @GetMapping("/health")
    public Map<String, String> health(){

        return Map.of(
                "service", "follow-up-service",
                "status","UP"
        );
    }

    @GetMapping
    public ResponseEntity<List<FollowUpTask>> getAllFollowUps(){
        return ResponseEntity.ok(followUpService.getAllFollowUps());
    }

    @GetMapping("/{id}")
    public ResponseEntity<FollowUpTask> getFollowUpById(
            @PathVariable Integer id){

        return followUpService.getFollowUpById(id)
                .map(ResponseEntity::ok)
                .orElseGet(()->
                        ResponseEntity.notFound().build()
                );
    }

    @PostMapping
    public ResponseEntity<FollowUpTask> createFollowUp(
            @RequestHeader("Idempotency-Key")
            String idempotencyKey,
            @RequestBody CreateFollowUpRequest request){

        FollowUpCreateResult result =
                followUpService.createFollowUp(
                        request,
                        idempotencyKey
                );

        FollowUpTask task = result.task();

        URI endpoint = URI.create("/follow-ups/" + task.taskId());

        if (result.created()){
            return ResponseEntity.created(endpoint).body(task);
        }

        return ResponseEntity.ok().location(endpoint).body(task);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>>
    handlesInvalidRequest(IllegalArgumentException ex){

        return ResponseEntity.badRequest()
                .body(Map.of(
                        "error", ex.getMessage()
                ));
    }

    @PatchMapping("/{taskId}/status")
    public FollowUpTask updateFollowStatus(
            @PathVariable Integer taskId,
            @RequestBody UpdateFollowUpStatusRequest request){

        return followUpService.updateFollowStatus(
                taskId,
                request
        );
    }
}
