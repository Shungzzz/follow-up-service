package org.microservices.followup.service;

import org.microservices.followup.dto.CreateFollowUpRequest;
import org.microservices.followup.dto.FollowUpCreateResult;
import org.microservices.followup.dto.UpdateFollowUpStatusRequest;
import org.microservices.followup.model.FollowUpStatus;
import org.microservices.followup.model.FollowUpTask;
import org.microservices.followup.repository.FollowUpRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Service
public class FollowUpService {

    private final FollowUpRepository followUpRepository;

    public FollowUpService(FollowUpRepository followUpRepository) {
        this.followUpRepository = followUpRepository;
    }

    public List<FollowUpTask> getAllFollowUps(){
        return followUpRepository.findAll();
    }

    public Optional<FollowUpTask> getFollowUpById(Integer taskId){
        return followUpRepository.findById(taskId);
    }

    @Transactional
    public FollowUpCreateResult createFollowUp(CreateFollowUpRequest request, String idempotencyKey){

        String key= normalizeIdempotencyKey(idempotencyKey);

        if (request == null){
            throw new IllegalArgumentException("Request is required.");
        }

        if (request.customerId() == null
                || request.customerId() <= 0){
            throw new IllegalArgumentException("A valid customer ID is required.");
        }

        if (request.reason() == null
                || request.reason().isBlank()
                || request.reason().length() > 500){
            throw new IllegalArgumentException("Reason must contain 1 to 500 characters.");
        }

        if (request.severity() == null){
            throw new IllegalArgumentException("Severity is required.");
        }

        String severity= request.severity().trim().toUpperCase(Locale.ROOT);

        if (!Set.of("LOW", "MEDIUM", "HIGH").contains(severity)){
            throw new IllegalArgumentException("Severity must be LOW, MEDIUM or HIGH.");
        }

        if (request.recommendedAction() == null
                || request.recommendedAction().isBlank()
                || request.recommendedAction().length() > 50){
            throw new IllegalArgumentException("Recommended action must contain 1 to 50 characters.");
        }

        Integer taskId;

        try {
            taskId = followUpRepository.insert(
                    request,
                    severity,
                    key
            );

        } catch (DuplicateKeyException e){

            FollowUpTask existingTask =
                    followUpRepository.findByIdempotencyKey(key)
                            .orElseThrow(()->
                                    new ResponseStatusException(
                                            HttpStatus.CONFLICT,
                                            "Request conflicts with an existing record."
                                    )
                            );

            if (!matchesOriginalRequest(existingTask, request, severity)){

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key was already used with a different request."
                );
            }

            return new FollowUpCreateResult(existingTask, false);
        }

        FollowUpTask createdTask =
                followUpRepository.findById(taskId)
                        .orElseThrow(()->
                                new IllegalStateException("Created task could not be retrieved.")
                        );

        return new FollowUpCreateResult(createdTask, true);
    }

    public FollowUpTask getFollowUpTask(Integer taskId){

        if (taskId <= 0){

            throw  new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Task ID must be psoitive."
            );
        }

        return followUpRepository.findById(taskId)
                .orElseThrow(()->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Follow-up task not found."
                        )
                );
    }

    @Transactional
    public FollowUpTask updateFollowStatus(Integer taskId, UpdateFollowUpStatusRequest request){

        if (request == null
                || request.status() == null
                || request.status().isBlank()){

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Status is required."
            );
        }

        FollowUpStatus newStatus;

        try {

            newStatus = FollowUpStatus.valueOf(
                    request.status()
                            .trim()
                            .toUpperCase(Locale.ROOT)
            );
        } catch (IllegalArgumentException e){

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid follow-up status."
            );
        }

        FollowUpTask existingTask = getFollowUpTask(taskId);

        FollowUpStatus currentStatus = FollowUpStatus.valueOf(existingTask.status());

        //No update required
        if (currentStatus == newStatus){
            return existingTask;
        }

        //Validate business rules
        if (!isValidTransition(currentStatus, newStatus)){

            throw  new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot change status from"
                        + currentStatus
                        + " to "
                        + newStatus
            );
        }

        int updatedRows = followUpRepository.updateStatus(
                taskId,
                currentStatus.name(),
                newStatus.name()
        );

        if (updatedRows == 0){

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The task was changed by another request."
            );
        }

        return getFollowUpTask(taskId);
    }

    private boolean isValidTransition(FollowUpStatus currentStatus, FollowUpStatus newStatus){

        return switch (currentStatus){

            case PENDING ->
                    newStatus == FollowUpStatus.IN_PROGRESS || newStatus == FollowUpStatus.CANCELLED;

            case IN_PROGRESS ->
                    newStatus == FollowUpStatus.COMPLETED || newStatus == FollowUpStatus.CANCELLED;

            case COMPLETED, CANCELLED -> false;
        };
    }

    private String normalizeIdempotencyKey(String key){

        if (key == null || key.isBlank()){

            throw new IllegalArgumentException("Idempotency-Key is required.");
        }

        try {

            String value = key.trim();

            UUID uuid = UUID.fromString(value);

            if (!uuid.toString().equalsIgnoreCase(value)){
                throw new IllegalArgumentException();
            }

            return uuid.toString();
        } catch (IllegalArgumentException e){

            throw new IllegalArgumentException("Idempotency-Key must be a valid UUID.");
        }
    }

    private boolean matchesOriginalRequest(
            FollowUpTask existingTask,
            CreateFollowUpRequest request,
            String normalizedSeverity){

        return Objects.equals(
                existingTask.customerId(),
                request.customerId()
        )
                && Objects.equals(
                        existingTask.reason(),
                        request.reason().trim()
        )
                && Objects.equals(
                        existingTask.severity(),
                        normalizedSeverity
        )
                && Objects.equals(
                        existingTask.recommendedAction(),
                        request.recommendedAction().trim()
        );

    }
}
