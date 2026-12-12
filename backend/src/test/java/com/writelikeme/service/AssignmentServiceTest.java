package com.writelikeme.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.writelikeme.dto.CreateAssignmentRequest;
import com.writelikeme.repository.InMemoryAssignmentRepository;
import org.junit.jupiter.api.Test;

class AssignmentServiceTest {
    private final InMemoryAssignmentRepository repository = new InMemoryAssignmentRepository();
    private final AssignmentService service = new AssignmentService(repository);

    @Test
    void createsAssignmentAndReturnsItInList() {
        var assignment = service.create(new CreateAssignmentRequest("Networks", "Study notes", "ruled"));

        assertEquals("Networks", assignment.title());
        assertEquals("Study notes", assignment.content());
        assertEquals(1, service.list().size());
        assertEquals(assignment.id(), service.list().get(0).id());
    }

    @Test
    void rejectsBlankContent() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.create(new CreateAssignmentRequest("Empty", "  ", "ruled")));
    }

    @Test
    void rejectsUnsupportedPageStyle() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.create(new CreateAssignmentRequest("Networks", "Study notes", "unknown")));
    }
}
