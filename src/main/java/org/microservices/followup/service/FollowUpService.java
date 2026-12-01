package org.microservices.followup.service;

import org.microservices.followup.dto.CreateFollowUpRequest;
import org.microservices.followup.dto.UpdateFollowUpStatusRequest;
import org.microservices.followup.model.FollowUpStatus;
import org.microservices.followup.model.FollowUpTask;
import org.microservices.followup.repository.FollowUpRepository;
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
    public FollowUpTask createFollowUp(CreateFollowUpRequest request){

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

        Integer taskId= followUpRepository.insert(request, severity);

        return followUpRepository.findById(taskId)
                .orElseThrow(()->
                        new IllegalStateException("Created task could not be retrieved."));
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
}
