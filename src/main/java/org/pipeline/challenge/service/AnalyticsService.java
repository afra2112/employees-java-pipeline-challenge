package org.pipeline.challenge.service;

import lombok.extern.slf4j.Slf4j;
import org.pipeline.challenge.model.Employee;
import org.pipeline.challenge.model.ValidationResult;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AnalyticsService {

    public Map<String, Long> countByDepartment(List<Employee> employees) {
        return employees.stream()
                .filter(e -> e.getDepartment() != null)
                .collect(Collectors.groupingBy(Employee::getDepartment, Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new   // LinkedHashMap preserves the sorted order
                ));
    }

    public Map<String, Long> countByAgeGroup(List<Employee> employees) {
        return employees.stream()
                .filter(e -> e.getAgeGroup() != null)
                .collect(Collectors.groupingBy(
                        Employee::getAgeGroup,
                        Collectors.counting()
                ));
    }

    public Map<String, Double> averageSalaryByDepartment(List<Employee> employees) {
        return employees.stream()
                .filter(e -> e.getDepartment() != null && e.getSalary() != null)
                .collect(Collectors.groupingBy(
                        Employee::getDepartment,
                        Collectors.averagingDouble(e -> Double.parseDouble(e.getSalary().trim()))
                ))
                .entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> Math.round(entry.getValue() * 100.0) / 100.0
                ));
    }

    public Map<String, Long> countByDepartmentAndAgeGroup(List<Employee> employees) {
        return employees.stream()
                .filter(e -> e.getDepartment() != null && e.getAgeGroup() != null)
                .collect(Collectors.groupingBy(
                        e -> e.getDepartment() + " — " + e.getAgeGroup(),
                        Collectors.counting()
                ));
    }

    public List<String> detectAnomalies(List<Employee> employees) {
        return employees.stream()
                .filter(e -> e.getValid() == true && e.getAge() != null && e.getSalary() != null)
                .map(this::checkForAnomaly)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toList());
    }

    private Optional<String> checkForAnomaly(Employee e) {
        int age       = Integer.parseInt(e.getAge().trim());
        double salary = Double.parseDouble(e.getSalary().trim());

        if (age < 22 && salary > 150_000) {
            return Optional.of(String.format(
                    "Employee '%s' (id=%s) is %d years old with salary $%.0f — unusual for the age",
                    e.getName(), e.getId(), age, salary));
        }
        if (salary > 500_000) {
            return Optional.of(String.format(
                    "Employee '%s' (id=%s) has an extremely high salary: $%.0f — please verify",
                    e.getName(), e.getId(), salary));
        }
        return Optional.empty();
    }

    public List<String> buildRecommendations(List<ValidationResult> results, int totalFetched) {
        List<String> recommendations = new ArrayList<>();

        long invalidCount = results.stream().filter(r -> !r.valid()).count();
        double invalidRate = totalFetched > 0 ? (double) invalidCount / totalFetched * 100 : 0;

        if (invalidRate > 10) {
            recommendations.add(String.format(
                    "%.1f%% of records failed validation — investigate the upstream data source for schema issues",
                    invalidRate));
        }

        Map<String, Long> errorPatterns = results.stream()
                .flatMap(r -> r.errors().stream())
                .collect(Collectors.groupingBy(e -> e.split(" ")[0], Collectors.counting()));

        errorPatterns.forEach((pattern, count) -> {
            if (count > 2) {
                recommendations.add(String.format(
                        "The error '%s...' appeared %d times — likely a systemic data quality issue",
                        pattern, count));
            }
        });

        if (recommendations.isEmpty()) {
            recommendations.add("Data quality looks good — no significant patterns detected");
        }

        return recommendations;
    }
}
