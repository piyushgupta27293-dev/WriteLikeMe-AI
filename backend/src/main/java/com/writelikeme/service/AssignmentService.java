package com.writelikeme.service;

import com.writelikeme.dto.CreateAssignmentRequest;
import com.writelikeme.entity.Assignment;
import com.writelikeme.repository.AssignmentRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class AssignmentService {
    private static final int MAX_CONTENT_LENGTH = 20_000;
    private final AssignmentRepository repository;

    public AssignmentService(AssignmentRepository repository) {
        this.repository = repository;
    }

    public Assignment create(CreateAssignmentRequest request) {
        if (request == null || request.content() == null || request.content().isBlank()) {
            throw new IllegalArgumentException("Assignment content is required.");
        }
        if (request.content().length() > MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException("Assignment content cannot exceed 20,000 characters.");
        }
        String pageStyle = request.pageStyle() == null ? "ruled" : request.pageStyle();
        if (!List.of("ruled", "plain", "margins", "college").contains(pageStyle)) {
            throw new IllegalArgumentException("Unsupported page style.");
        }
        String title = request.title() == null || request.title().isBlank()
                ? "Untitled assignment"
                : request.title().strip();
        Assignment assignment = new Assignment(
                UUID.randomUUID().toString(),
                title,
                request.content().strip(),
                pageStyle,
                Instant.now());
        return repository.save(assignment);
    }

    public List<Assignment> list() {
        return repository.findAll();
    }
}
