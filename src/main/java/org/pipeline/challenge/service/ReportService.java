package org.pipeline.challenge.service;

import com.opencsv.CSVWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.pipeline.challenge.model.Employee;
import org.pipeline.challenge.model.ValidationResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {

    @Value("${report.output.folder}")
    private String outputFolder;

    private final ObjectMapper objectMapper;

    private static final String LINE = "─".repeat(62);
    private static final String DOUBLE_LINE = "═".repeat(62);

    public void printConsoleReport(
            Map<String, Long> byDepartment,
            Map<String, Long>   byAgeGroup,
            Map<String, Double> avgSalary,
            Map<String, Long>   byDeptAndAge,
            int totalFetched,
            int totalValid,
            int totalInvalid,
            List<String> anomalies,
            List<String> recommendations) {

        System.out.println();
        System.out.println(DOUBLE_LINE);
        System.out.println("  EMPLOYEE PIPELINE REPORT");
        System.out.printf("  Generated: %s%n",
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        System.out.println(DOUBLE_LINE);
        System.out.printf("  Fetched from API : %d%n", totalFetched);
        System.out.printf("  Valid records    : %d%n", totalValid);
        System.out.printf("  Invalid records  : %d%n", totalInvalid);
        System.out.println(LINE);

        // --- Department table ---
        System.out.println();
        System.out.println("  EMPLOYEES BY DEPARTMENT");
        System.out.println("  " + LINE);
        System.out.printf("  %-20s %8s  %14s%n", "Department", "Count", "Avg. Salary");
        System.out.println("  " + LINE);
        for (String dept : byDepartment.keySet()) {
            double avg = avgSalary.getOrDefault(dept, 0.0);
            System.out.printf("  %-20s %8d  $%13.0f%n", dept, byDepartment.get(dept), avg);
        }

        // --- Age group table ---
        System.out.println();
        System.out.println("  EMPLOYEES BY AGE GROUP");
        System.out.println("  " + LINE);
        System.out.printf("  %-20s %8s%n", "Age Group", "Count");
        System.out.println("  " + LINE);
        for (String group : byAgeGroup.keySet()) {
            System.out.printf("  %-20s %8d%n", group, byAgeGroup.get(group));
        }

        // --- Multi-dimensional: department x age group ---
        System.out.println();
        System.out.println("  BREAKDOWN: DEPARTMENT × AGE GROUP");
        System.out.println("  " + LINE);
        System.out.printf("  %-38s %8s%n", "Segment", "Count");
        System.out.println("  " + LINE);
        byDeptAndAge.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .forEach(e -> System.out.printf("  %-38s %8d%n", e.getKey(), e.getValue()));

        System.out.println();
        System.out.println("  ANOMALIES");
        System.out.println("  " + LINE);
        if (anomalies.isEmpty()) {
            System.out.println("  None detected.");
        } else {
            anomalies.forEach(a -> System.out.println("  [!] " + a));
        }

        System.out.println();
        System.out.println("  RECOMMENDATIONS");
        System.out.println("  " + LINE);
        recommendations.forEach(r -> System.out.println("  →  " + r));

        System.out.println();
        System.out.println(DOUBLE_LINE);
        System.out.println();
    }

    public void exportCsv(Map<String, Long> byDeptAndAge) {
        ensureOutputFolder();
        String path = outputFolder + "/employee_analytics.csv";

        try (CSVWriter writer = new CSVWriter(new FileWriter(path))) {
            writer.writeNext(new String[]{"Segment (Department — Age Group)", "Employee Count"});
            byDeptAndAge.forEach((key, count) ->
                    writer.writeNext(new String[]{key, String.valueOf(count)}));
            log.info("CSV exported → {}", path);
        } catch (IOException e) {
            log.error("Failed to write CSV: {}", e.getMessage());
        }
    }

    public void exportJson(
            List<Employee>        employees,
            List<ValidationResult> validationResults,
            Map<String, Long>     byDepartment,
            Map<String, Long>     byAgeGroup,
            Map<String, Double>   avgSalary,
            List<String>          anomalies,
            List<String>          recommendations) {

        ensureOutputFolder();
        String path = outputFolder + "/employee_report.json";

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("generatedAt", LocalDateTime.now().toString());
        report.put("summary", Map.of(
                "totalEmployees", employees.size(),
                "validCount", employees.stream().filter(employee -> employee.getValid() == true).count(),
                "invalidCount", employees.stream().filter(e -> e.getValid() == false).count()
        ));
        report.put("employeesByDepartment", byDepartment);
        report.put("employeesByAgeGroup", byAgeGroup);
        report.put("averageSalaryByDepartment", avgSalary);
        report.put("anomalies", anomalies);
        report.put("recommendations", recommendations);
        report.put("validationResults", validationResults.stream()
                .filter(ValidationResult::hasErrors)
                .map(r -> Map.of(
                        "id", r.employeeId() != null ? r.employeeId() : "N/A",
                        "name", r.employeeName() != null ? r.employeeName() : "N/A",
                        "errors", r.errors()
                ))
                .toList());

        objectMapper.writerWithDefaultPrettyPrinter()
                .writeValue(new File(path), report);

        log.info("JSON exported → {}", path);
    }

    private void ensureOutputFolder() {
        File folder = new File(outputFolder);
        if (!folder.exists()) {
            folder.mkdirs();
        }
    }
}