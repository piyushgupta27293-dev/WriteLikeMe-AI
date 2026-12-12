package com.writelikeme.controller;

import com.writelikeme.dto.CreateAssignmentRequest;
import com.writelikeme.dto.GenerateRequest;
import com.writelikeme.dto.GenerateResponse;
import com.writelikeme.entity.Assignment;
import com.writelikeme.service.AiEngineService;
import com.writelikeme.service.AssignmentService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class ApiController {
    private final AssignmentService assignmentService;
    private final AiEngineService aiEngineService;

    public ApiController(AssignmentService assignmentService, AiEngineService aiEngineService) {
        this.assignmentService = assignmentService;
        this.aiEngineService = aiEngineService;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "WriteLikeMe AI API");
    }

    @GetMapping("/assignments")
    public List<Assignment> listAssignments() {
        return assignmentService.list();
    }

    @PostMapping("/assignments")
    public ResponseEntity<Assignment> createAssignment(@RequestBody CreateAssignmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assignmentService.create(request));
    }

    @PostMapping("/generate")
    public GenerateResponse generate(@RequestBody GenerateRequest request) {
        return aiEngineService.generate(request);
    }
}

@RestControllerAdvice
class ApiExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(Map.of("error", exception.getMessage()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> downstreamFailure(ResponseStatusException exception) {
        HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
        return ResponseEntity.status(status).body(Map.of("error", exception.getReason()));
    }
}
