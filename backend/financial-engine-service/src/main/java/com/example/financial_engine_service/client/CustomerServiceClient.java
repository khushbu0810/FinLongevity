
package com.example.financial_engine_service.client;

import com.example.financial_engine_service.dto.CustomerFinancialDataResponse;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.function.Supplier;

@Component
public class CustomerServiceClient {

    private final RestClient restClient;
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final RetryRegistry retryRegistry;

    public CustomerServiceClient(
            @Qualifier("customerServiceRestClient") RestClient customerServiceRestClient,
            CircuitBreakerRegistry circuitBreakerRegistry,
            RetryRegistry retryRegistry) {

        this.restClient = customerServiceRestClient;
        this.circuitBreakerRegistry = circuitBreakerRegistry;
        this.retryRegistry = retryRegistry;
    }

    public CustomerFinancialDataResponse getCustomerFinancialData(Long userId, String email, String role) {

        JsonNode profile = get(userId, email, role, "/api/customers/me");
        JsonNode employment = getOptional(userId, email, role, "/api/customers/me/employment");
        JsonNode incomeSources = getOptional(userId, email, role, "/api/customers/me/income-sources");
        JsonNode assets = getOptional(userId, email, role, "/api/customers/me/assets");
        JsonNode liabilities = getOptional(userId, email, role, "/api/customers/me/liabilities");
        JsonNode activeExpenses = getOptional(userId, email, role, "/api/customers/me/expenses/active");
        JsonNode riskProfile = getOptional(userId, email, role, "/api/customers/me/risk-profile");
        JsonNode household = getOptional(userId, email, role, "/api/customers/me/household");

        return new CustomerFinancialDataResponse(
                profile, employment, incomeSources, assets,
                liabilities, activeExpenses, riskProfile, household
        );
    }

    private JsonNode get(Long userId, String email, String role, String path) {
        return executeWithResilience("customerService", () ->
                restClient.get()
                        .uri(path)
                        .headers(headers -> addIdentityHeaders(headers, userId, email, role))
                        .accept(MediaType.APPLICATION_JSON)
                        .retrieve()
                        .body(JsonNode.class));
    }

    private JsonNode getOptional(Long userId, String email, String role, String path) {
        try {
            return get(userId, email, role, path);
        } catch (HttpClientErrorException.NotFound ex) {
            return null;
        }
    }

    private <T> T executeWithResilience(String instanceName, Supplier<T> supplier) {
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(instanceName);
        Retry retry = retryRegistry.retry(instanceName);
        Supplier<T> decoratedSupplier = Retry.decorateSupplier(
                retry,
                CircuitBreaker.decorateSupplier(
                        circuitBreaker,
                        supplier
                )
        );

        return decoratedSupplier.get();
    }

    private void addIdentityHeaders(HttpHeaders headers, Long userId, String email, String role) {
        headers.set("X-Authenticated-User-Id", userId.toString());
        headers.set("X-Authenticated-User-Email", email);
        headers.set("X-Authenticated-User-Role", role);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
    }
}
