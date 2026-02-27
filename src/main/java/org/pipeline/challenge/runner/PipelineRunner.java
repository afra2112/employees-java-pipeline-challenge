package org.pipeline.challenge.runner;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.pipeline.challenge.model.Employee;
import org.pipeline.challenge.model.ValidationResult;
import org.pipeline.challenge.service.AnalyticsService;
import org.pipeline.challenge.service.ApiService;
import org.pipeline.challenge.service.ReportService;
import org.pipeline.challenge.service.ValidationService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class PipelineRunner implements CommandLineRunner {

    private final ApiService apiService;
    private final ValidationService validationService;
    private final AnalyticsService analyticsService;
    private final ReportService reportService;

    @Override
    public void run(String... args) {
        log.info("Pipeline starting");

        //1 getting employees
        List<Employee> employees = apiService.getEmployees();
        if (employees.isEmpty()) {
            log.warn("No data received from the API — will continue but with an empty dataset");
        }

        //2 validate employees
        List<ValidationResult> validationResults = validationService.validateAll(employees);

        List<Employee> validEmployees = employees.stream()
                .filter(e -> e.getValid() == true)
                .toList();

        //3 analytics
        Map<String, Long> byDepartment = analyticsService.countByDepartment(validEmployees);
        Map<String, Long> byAgeGroup = analyticsService.countByAgeGroup(validEmployees);
        Map<String, Double> avgSalary = analyticsService.averageSalaryByDepartment(validEmployees);
        Map<String, Long> byDeptAndAge = analyticsService.countByDepartmentAndAgeGroup(validEmployees);
        List<String> anomalies = analyticsService.detectAnomalies(validEmployees);
        List<String> recommendations = analyticsService.buildRecommendations(validationResults, employees.size());

        int totalInvalid = employees.size() - validEmployees.size();

        //4 report
        reportService.printConsoleReport(
                byDepartment, byAgeGroup, avgSalary, byDeptAndAge,
                employees.size(), validEmployees.size(), totalInvalid,
                anomalies, recommendations
        );
        reportService.exportCsv(byDeptAndAge);
        reportService.exportJson(
                employees, validationResults,
                byDepartment, byAgeGroup, avgSalary,
                anomalies, recommendations
        );

        log.info("Pipeline completed successfully");
    }
}
