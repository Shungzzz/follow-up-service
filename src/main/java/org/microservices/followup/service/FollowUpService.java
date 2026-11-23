package org.microservices.followup.service;

import org.microservices.followup.dto.CreateFollowUpRequest;
import org.microservices.followup.model.FollowUpTask;
import org.microservices.followup.repository.FollowUpRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
}
