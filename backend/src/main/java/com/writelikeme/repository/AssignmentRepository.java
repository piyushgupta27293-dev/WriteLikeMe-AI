package com.writelikeme.repository;

import com.writelikeme.entity.Assignment;
import java.util.List;
import java.util.Optional;

public interface AssignmentRepository {
    Assignment save(Assignment assignment);

    List<Assignment> findAll();

    Optional<Assignment> findById(String id);
}
