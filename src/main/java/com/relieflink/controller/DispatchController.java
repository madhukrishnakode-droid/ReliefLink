package com.relieflink.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.relieflink.dto.AssignTaskRequest;
import com.relieflink.dto.TaskStatusRequest;
import com.relieflink.dto.ReassignTaskRequest;
import com.relieflink.dto.DeliveryConfirmationRequest;
import com.relieflink.dto.DispatchResponse;
import com.relieflink.dto.HistoryResponse;

import com.relieflink.enums.DispatchStatus;
import com.relieflink.service.DispatchService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/dispatches")
@RequiredArgsConstructor
public class DispatchController {

    private final DispatchService dispatchService;


    // 1. Coordinator manually assigns task
    @PostMapping
    public ResponseEntity<DispatchResponse> assignTask(

            Principal principal,

            @Valid
            @RequestBody
            AssignTaskRequest request) {

        DispatchResponse response =
                dispatchService.assignTask(
                    principal.getName(),
                    request
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    // 2. Volunteer views own tasks
    @GetMapping("/my-tasks")
    public ResponseEntity<Page<DispatchResponse>>
            getMyTasks(

                Principal principal,

                @RequestParam(required = false)
                DispatchStatus status,

                @PageableDefault(size = 10)
                Pageable pageable) {

        return ResponseEntity.ok(
            dispatchService.getMyTasks(
                principal.getName(),
                status,
                pageable
            )
        );
    }


    // 3. Coordinator views assigned tasks
    @GetMapping("/coordinator")
    public ResponseEntity<Page<DispatchResponse>>
            getCoordinatorTasks(

                Principal principal,

                @PageableDefault(size = 10)
                Pageable pageable) {

        return ResponseEntity.ok(
            dispatchService.getCoordinatorTasks(
                principal.getName(),
                pageable
            )
        );
    }


    // 4. View particular dispatch task
    @GetMapping("/{dispatchId}")
    public ResponseEntity<DispatchResponse> getTask(

            Principal principal,

            @PathVariable("dispatchId")
            Long dispatchId) {

        return ResponseEntity.ok(
            dispatchService.getTask(
                principal.getName(),
                dispatchId
            )
        );
    }


    // 5. Volunteer manually updates task status
    @PatchMapping("/{dispatchId}/status")
    public ResponseEntity<DispatchResponse>
            updateStatus(

                Principal principal,

                @PathVariable("dispatchId")
                Long dispatchId,

                @Valid
                @RequestBody
                TaskStatusRequest request) {

        return ResponseEntity.ok(
            dispatchService.updateStatus(
                principal.getName(),
                dispatchId,
                request
            )
        );
    }


    // 6. Coordinator manually reassigns task
    @PatchMapping("/{dispatchId}/reassign")
    public ResponseEntity<DispatchResponse>
            reassignTask(

                Principal principal,

                @PathVariable("dispatchId")
                Long dispatchId,

                @Valid
                @RequestBody
                ReassignTaskRequest request) {

        return ResponseEntity.ok(
            dispatchService.reassignTask(
                principal.getName(),
                dispatchId,
                request
            )
        );
    }


    // 7. Coordinator manually verifies delivery
    @PostMapping("/{dispatchId}/confirm-delivery")
    public ResponseEntity<DispatchResponse>
            confirmDelivery(

                Principal principal,

                @PathVariable("dispatchId")
                Long dispatchId,

                @Valid
                @RequestBody
                DeliveryConfirmationRequest request) {

        DispatchResponse response =
                dispatchService.confirmDelivery(
                    principal.getName(),
                    dispatchId,
                    request
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    // 8. View dispatch status history
    @GetMapping("/{dispatchId}/history")
    public ResponseEntity<List<HistoryResponse>>
            getHistory(

                Principal principal,

                @PathVariable("dispatchId")
                Long dispatchId) {

        return ResponseEntity.ok(
            dispatchService.getHistory(
                principal.getName(),
                dispatchId
            )
        );
    }
}