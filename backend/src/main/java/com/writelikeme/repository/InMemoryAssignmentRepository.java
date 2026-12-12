package com.writelikeme.repository;

import com.writelikeme.entity.Assignment;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryAssignmentRepository implements AssignmentRepository {
    private final ConcurrentHashMap<String, Assignment> assignments = new ConcurrentHashMap<>();

    @Override
    public Assignment save(Assignment assignment) {
        assignments.put(assignment.id(), assignment);
        return assignment;
    }

    @Override
    public List<Assignment> findAll() {
        return assignments.values().stream()
                .sorted(Comparator.comparing((@NonNull Assignment assignment) -> assignment.createdAt()).reversed())
                .toList();
    }

    @Override
    public Optional<Assignment> findById(String id) {
        return Optional.ofNullable(assignments.get(id));
    }
}
