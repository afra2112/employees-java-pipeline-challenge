package org.pipeline.challenge.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.pipeline.challenge.model.ApiResponse;
import org.pipeline.challenge.model.Employee;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import tools.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@RequiredArgsConstructor
public class
ApiService {

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    @Value("${api.endpoint}")
    private String endpoint;

    @Value("${api.max-retries}")
    private int maxRetries;

    public List<Employee> getEmployees() {
        AtomicInteger attempt = new AtomicInteger(0);

        while (attempt.get() < maxRetries) {
            int current = attempt.incrementAndGet();
            log.info("API call attempt {}/{}", current, maxRetries);

            long startTime = System.currentTimeMillis();

            try {
                List<Employee> employees = webClient.get()
                        .uri(endpoint)
                        .exchangeToMono(response -> {
                            long latency = System.currentTimeMillis() - startTime;
                            HttpStatusCode status = response.statusCode();

                            log.info("Response received — status: {} ({}) — latency: {}ms",
                                    status.value(), resolveCategory(status), latency);

                            logRelevantHeaders(response.headers().asHttpHeaders().toSingleValueMap());

                            if (status.is2xxSuccessful()) {
                                return response.bodyToMono(ApiResponse.class);
                            }

                            return response.createException().flatMap(ex -> {
                                throw ex;
                            });
                        })
                        .map(apiResponse -> {
                            if (apiResponse == null || apiResponse.getData() == null) {
                                log.warn("API returned a 200 but the data field was empty");
                                return Collections.<Employee>emptyList();
                            }
                            return apiResponse.getData();
                        })
                        .block();

                log.info("Successfully fetched {} employees", employees != null ? employees.size() : 0);
                if (employees == null || employees.isEmpty()) {
                    log.warn("API returned empty dataset — switching to mock");
                    return loadMockData();
                }

                return employees;

            } catch (WebClientResponseException e) {
                long latency = System.currentTimeMillis() - startTime;
                int statusCode = e.getStatusCode().value();
                log.warn("HTTP error — status: {} — latency: {}ms — message: {}", statusCode, latency, e.getMessage());

                // 4xx — stop
                if (e.getStatusCode().is4xxClientError() && statusCode != HttpStatus.TOO_MANY_REQUESTS.value()) {
                    log.error("Client error {} — will not retry (check URL or credentials)", statusCode);
                    return Collections.emptyList();
                }

                // 429 — wait more
                if (statusCode == HttpStatus.TOO_MANY_REQUESTS.value()) {
                    log.warn("Rate limited (429) — waiting before retry...");
                }

                waitBeforeRetry(current);

            } catch (Exception e) {
                long latency = System.currentTimeMillis() - startTime;
                log.warn("Connection error on attempt {} ({}ms): {}", current, latency, e.getMessage());
                waitBeforeRetry(current);
            }
        }

        log.error("All {} attempts exhausted — could not reach the API", maxRetries);
        log.warn("API unavailable — switching to mock dataset");

        return loadMockData();
    }

    private String resolveCategory(HttpStatusCode status) {
        if (status.is2xxSuccessful()) return "2xx Success";
        if (status.is4xxClientError()) return "4xx Client Error";
        if (status.is5xxServerError()) return "5xx Server Error";
        return "Other";
    }

    private void logRelevantHeaders(java.util.Map<String, String> headers) {
        String[] keysToLog = {"Content-Type", "X-RateLimit-Remaining", "X-Request-Id", "Retry-After"};
        for (String key : keysToLog) {
            if (headers.containsKey(key)) {
                log.debug("  Header {}: {}", key, headers.get(key));
            }
        }
    }

    private void waitBeforeRetry(int attempt) {
        long waitSeconds = (long) Math.pow(2, attempt);
        log.info("Waiting {}s before next attempt...", waitSeconds);
        try {
            Thread.sleep(waitSeconds * 1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private List<Employee> loadMockData() {

        log.info("Loading mock dataset");

        try (InputStream is = getClass().getClassLoader()
                .getResourceAsStream("mock-employees.json")) {

            if (is == null) {
                log.error("mock-employees.json not found in resources folder");
                return Collections.emptyList();
            }

            ApiResponse response = objectMapper.readValue(is, ApiResponse.class);

            if (response.getData() == null) {
                log.warn("Mock file loaded but 'data' field is empty");
                return Collections.emptyList();
            }

            log.info("Mock dataset loaded successfully — {} records",
                    response.getData().size());

            return response.getData();

        } catch (Exception e) {
            log.error("Failed to deserialize mock data: {}", e.getMessage(), e);
            return Collections.emptyList();
        }
    }
}