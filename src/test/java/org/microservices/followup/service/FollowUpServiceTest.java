package org.microservices.followup.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.microservices.followup.dto.CreateFollowUpRequest;
import org.microservices.followup.dto.FollowUpCreateResult;
import org.microservices.followup.dto.UpdateFollowUpStatusRequest;
import org.microservices.followup.model.FollowUpTask;
import org.microservices.followup.repository.FollowUpRepository;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FollowUpServiceTest {

    @Mock
    private FollowUpRepository repository;
    @InjectMocks
    private FollowUpService service;
    private static final String KEY= "550e8400-e29b-41d4-a716-446655440000";

    private static final CreateFollowUpRequest REQUEST=
            new CreateFollowUpRequest(
                    3L,
                    "Verify customer information",
                    "MEDIUM",
                    "CONTACT_CUSTOMER"
            );

    private FollowUpTask task(String status){

        LocalDateTime timestamp= LocalDateTime.of(2026,12,3,10,0);

        return new FollowUpTask(
                7,
                3L,
                REQUEST.reason(),
                REQUEST.severity(),
                REQUEST.recommendedAction(),
                status,
                timestamp,
                timestamp
        );
    }

    @Test
    void shouldCreateNewFollowUp(){

        //Arrange
        FollowUpTask expected = task("PENDING");

        when(repository.insert(
                REQUEST, "MEDIUM", KEY
        )).thenReturn(7);

        when(repository.findById(7))
                .thenReturn(Optional.of(expected));

        //Act
        FollowUpCreateResult result = service.createFollowUp(REQUEST,KEY);

        //Assert
        assertTrue(result.created());
        assertEquals(expected, result.task());

        verify(repository).insert(
                REQUEST, "MEDIUM", KEY
        );

        verify(repository).findById(7);
    }

    @Test
    void shouldReturnExistingTaskForDuplicateKey(){

        FollowUpTask existing = task("PENDING");

        when(repository.insert(
                REQUEST, "MEDIUM", KEY
        )).thenThrow(
                new DuplicateKeyException("Duplicate key")
        );

        when(repository.findByIdempotencyKey(KEY))
                .thenReturn(Optional.of(existing));

        FollowUpCreateResult result = service.createFollowUp(REQUEST, KEY);

        assertFalse(result.created());
        assertEquals(existing, result.task());

        verify(repository, times(1))
                .insert(REQUEST, "MEDIUM", KEY);

        verify(repository)
                .findByIdempotencyKey(KEY);
    }

    @Test
    void shouldRejectSameKeyWithDifferentPayload(){

        CreateFollowUpRequest changedRequest =
                new CreateFollowUpRequest(
                        3L,
                        "Different reason",
                        "MEDIUM",
                        "CONTACT_CUSTOMER"
                );

        when(repository.insert(
                changedRequest, "MEDIUM", KEY
        )).thenThrow(
                new DuplicateKeyException("Duplicate key")
        );

        when(repository.findByIdempotencyKey(KEY))
                .thenReturn(
                        Optional.of(task("PENDING"))
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.createFollowUp(
                                changedRequest,
                                KEY
                        )
                );

        assertEquals(
                409,
                exception.getStatusCode().value()
        );
    }

    @Test
    void shouldRejectInvalidIdempotencyKey(){

        assertThrows(
                IllegalArgumentException.class,
                () -> service.createFollowUp(
                        REQUEST,
                        "invalid-key"
                )
        );

        verifyNoMoreInteractions(repository);
    }

    @Test
    void shouldRejectInvalidSeverity(){

        CreateFollowUpRequest invalid=
                new CreateFollowUpRequest(
                        3L,
                        "Verify customer",
                        "URGENT",
                        "CONTACT_CUSTOMER"
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> service.createFollowUp(
                        invalid, KEY
                )
        );

        verifyNoInteractions(repository);
    }

    @Test
    void shouldStartPendingTask(){

        when(repository.findById(7))
                .thenReturn(
                        Optional.of(task("PENDING")),
                        Optional.of(task("IN_PROGRESS"))
                );

        when(repository.updateStatus(
                7L, "PENDING", "IN_PROGRESS"
        )).thenReturn(1);

        FollowUpTask result =
                service.updateFollowStatus(
                        7,
                        new UpdateFollowUpStatusRequest(
                                "IN_PROGRESS"
                        )
                );

        assertEquals("IN_PROGRESS", result.status());

        verify(repository).updateStatus(
                7L, "PENDING", "IN_PROGRESS"
        );
    }

    @Test
    void shouldRejectInvalidStatusTransition(){

        when(repository.findById(7))
                .thenReturn(
                        Optional.of(task("COMPLETED"))
                );

        ResponseStatusException exception=
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.updateFollowStatus(
                                7,
                                new UpdateFollowUpStatusRequest(
                                        "PENDING"
                                )
                        )
                );

        assertEquals(
                409,
                exception.getStatusCode().value()
        );

        verify(repository, never()).updateStatus(
                anyLong(),
                anyString(),
                anyString()
        );
    }

    @Test
    void shouldNotUpdateTaskWhenStatusIsUnchanged(){

        FollowUpTask existing = task("COMPLETED");

        when(repository.findById(7))
                .thenReturn(Optional.of(existing));

        FollowUpTask result =
                service.updateFollowStatus(
                        7,
                        new UpdateFollowUpStatusRequest(
                                "COMPLETED"
                        )
                );

        assertEquals(existing, result);

        verify(repository, never()).updateStatus(
                anyLong(),
                anyString(),
                anyString()
        );
    }

    @Test
    void shouldRejectConcurrentStatusChange(){

        when(repository.findById(7))
                .thenReturn(
                        Optional.of(task("IN_PROGRESS"))
                );

        when(repository.updateStatus(
                7L, "IN_PROGRESS", "COMPLETED"
        )).thenReturn(0);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.updateFollowStatus(
                                7,
                                new UpdateFollowUpStatusRequest(
                                        "COMPLETED"
                                )
                        )
                );

        assertEquals(
                409,
                exception.getStatusCode().value()
        );
    }
}
