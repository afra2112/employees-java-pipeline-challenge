package org.pipeline.challenge.service;

import lombok.extern.slf4j.Slf4j;
import org.pipeline.challenge.model.Employee;
import org.pipeline.challenge.model.ValidationResult;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class ValidationService {

    private static final String[] DEPARTMENTS = {
            "Engineering", "Marketing", "Finance", "HR", "Sales", "Legal", "Operations"
    };

    private static final int MIN_AGE    = 18;
    private static final int MAX_AGE    = 100;
    private static final double MIN_SALARY = 1.0;

    public List<ValidationResult> validateAll(List<Employee> employees) {
        log.info("Starting validation of {} employees", employees.size());

        List<ValidationResult> results = new ArrayList<>();

        for (Employee employee : employees) {
            ValidationResult result = validate(employee);
            results.add(result);

            if (result.valid()) {
                enrich(employee);
                employee.setValid(true);
            } else {
                log.warn("Invalid employee [id={}] errors: {}", employee.getId(), result.errors());
            }
        }

        long valid   = results.stream().filter(ValidationResult::valid).count();
        long invalid = results.stream().filter(r -> !r.valid()).count();
        log.info("Validation complete — valid: {} | invalid: {}", valid, invalid);

        return results;
    }

    private ValidationResult validate(Employee employee) {
        List<String> errors = new ArrayList<>();

        // Rule 1: name must not be blank
        if (employee.getName() == null || employee.getName().isBlank()) {
            errors.add("name is missing or blank");
        }

        // Rule 2 & 3: age must be a number in the valid range
        if (employee.getAge() == null || employee.getAge().isBlank()) {
            errors.add("age is missing");
        } else {
            try {
                int age = Integer.parseInt(employee.getAge().trim());
                if (age < MIN_AGE || age > MAX_AGE) {
                    errors.add(String.format("age %d is outside the allowed range (%d-%d)", age, MIN_AGE, MAX_AGE));
                }
            } catch (NumberFormatException e) {
                errors.add("age is not a valid integer: '" + employee.getAge() + "'");
            }
        }

        // Rule 4 & 5: salary must be a positive number
        if (employee.getSalary() == null || employee.getSalary().isBlank()) {
            errors.add("salary is missing");
        } else {
            try {
                double salary = Double.parseDouble(employee.getSalary().trim());
                if (salary < MIN_SALARY) {
                    errors.add(String.format("salary %.2f is not positive", salary));
                }
            } catch (NumberFormatException e) {
                errors.add("salary is not a valid number: '" + employee.getSalary() + "'");
            }
        }

        return errors.isEmpty()
                ? ValidationResult.ok(employee.getId(), employee.getName())
                : ValidationResult.fail(employee.getId(), employee.getName(), errors);
    }

    private void enrich(Employee employee) {
        try {
            int id = Integer.parseInt(employee.getId());
            employee.setDepartment(DEPARTMENTS[id % DEPARTMENTS.length]);
        } catch (NumberFormatException e) {
            employee.setDepartment("General");
        }

        int age = Integer.parseInt(employee.getAge().trim());
        if (age < 30) {
            employee.setAgeGroup("Under 30");
        } else if (age < 40) {
            employee.setAgeGroup("30-39");
        } else if (age < 50) {
            employee.setAgeGroup("40-49");
        } else {
            employee.setAgeGroup("50+");
        }
    }
}
