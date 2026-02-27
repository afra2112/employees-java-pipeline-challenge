package org.pipeline.challenge.model;

import java.util.List;

public record ValidationResult(
        String employeeId,
        String employeeName,
        boolean valid,
        List<String> errors
) {

    public static ValidationResult ok(String id, String name) {
        return new ValidationResult(id, name, true, List.of());
    }

    public static ValidationResult fail(String id, String name, List<String> errors) {
        return new ValidationResult(id, name, false, List.copyOf(errors));
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }
}
