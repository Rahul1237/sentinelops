package com.sentinelops.order.client;

import com.sentinelops.common.messaging.CorrelationIds;
import com.sentinelops.common.messaging.IdempotencyKeys;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Configuration
class CommerceClients {

    @Bean
    @Qualifier("inventoryRestClient")
    RestClient inventoryRestClient(
            ObjectProvider<RestClient.Builder> builders,
            @Value("${sentinelops.commerce.inventory-base-url}") String baseUrl
    ) {
        return client(builders.getObject(), baseUrl);
    }

    @Bean
    @Qualifier("paymentRestClient")
    RestClient paymentRestClient(
            ObjectProvider<RestClient.Builder> builders,
            @Value("${sentinelops.commerce.payment-base-url}") String baseUrl
    ) {
        return client(builders.getObject(), baseUrl);
    }

    @Bean
    InventoryClient inventoryClient(@Qualifier("inventoryRestClient") RestClient inventory) {
        return new InventoryHttpClient(inventory);
    }

    @Bean
    PaymentClient paymentClient(@Qualifier("paymentRestClient") RestClient payments) {
        return new PaymentHttpClient(payments);
    }

    private static RestClient client(RestClient.Builder builder, String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(500));
        factory.setReadTimeout(Duration.ofSeconds(3));
        return builder.requestFactory(factory).baseUrl(baseUrl).build();
    }

    private record InventoryHttpClient(RestClient http) implements InventoryClient {

        @Override
        public UUID reserve(UUID orderId, List<com.sentinelops.order.domain.OrderLineDraft> lines, String idempotencyKey, String correlationId) {
            try {
                ReservationResponse response = http.post()
                        .uri("/api/inventory/reservations")
                        .headers(headers -> headers(headers, idempotencyKey, correlationId))
                        .body(new ReserveRequest(orderId, lines.stream()
                                .map(line -> new ReserveLine(line.sku(), line.quantity()))
                                .toList()))
                        .retrieve()
                        .onStatus(status -> status.value() == 409, (httpRequest, httpResponse) -> {
                            throw new InsufficientStockException("insufficient stock");
                        })
                        .onStatus(HttpStatusCode::isError, (httpRequest, httpResponse) -> {
                            throw new DownstreamUnavailableException("inventory status " + httpResponse.getStatusCode().value());
                        })
                        .body(ReservationResponse.class);
                if (response == null || response.reservationId() == null) {
                    throw new DownstreamUnavailableException("inventory returned an empty reservation");
                }
                return response.reservationId();
            } catch (InsufficientStockException | DownstreamUnavailableException exception) {
                throw exception;
            } catch (RestClientException exception) {
                throw new DownstreamUnavailableException("inventory unreachable", exception);
            }
        }

        @Override
        public void release(UUID orderId, String correlationId) {
            try {
                http.post()
                        .uri("/api/inventory/reservations/{orderId}/release", orderId)
                        .headers(headers -> headers.set(CorrelationIds.HEADER, correlationId))
                        .retrieve()
                        .onStatus(HttpStatusCode::isError, (httpRequest, httpResponse) -> {
                            throw new DownstreamUnavailableException("inventory release status " + httpResponse.getStatusCode().value());
                        })
                        .toBodilessEntity();
            } catch (DownstreamUnavailableException exception) {
                throw exception;
            } catch (RestClientException exception) {
                throw new DownstreamUnavailableException("inventory release unreachable", exception);
            }
        }
    }

    private record PaymentHttpClient(RestClient http) implements PaymentClient {

        @Override
        public UUID charge(UUID orderId, BigDecimal amount, String currency, String idempotencyKey, String correlationId) {
            try {
                PaymentResponse response = http.post()
                        .uri("/api/payments")
                        .headers(headers -> headers(headers, idempotencyKey, correlationId))
                        .body(new ChargeRequest(orderId, amount, currency))
                        .retrieve()
                        .onStatus(status -> status.value() == 402, (httpRequest, httpResponse) -> {
                            throw new PaymentDeclinedException("payment declined");
                        })
                        .onStatus(HttpStatusCode::isError, (httpRequest, httpResponse) -> {
                            throw new DownstreamUnavailableException("payment status " + httpResponse.getStatusCode().value());
                        })
                        .body(PaymentResponse.class);
                if (response == null || response.paymentId() == null) {
                    throw new DownstreamUnavailableException("payment returned an empty result");
                }
                return response.paymentId();
            } catch (PaymentDeclinedException | DownstreamUnavailableException exception) {
                throw exception;
            } catch (RestClientException exception) {
                throw new DownstreamUnavailableException("payment unreachable", exception);
            }
        }
    }

    private static void headers(org.springframework.http.HttpHeaders headers, String idempotencyKey, String correlationId) {
        headers.set(IdempotencyKeys.HEADER, idempotencyKey);
        headers.set(CorrelationIds.HEADER, correlationId);
    }

    private record ReserveRequest(UUID orderId, List<ReserveLine> lines) {
    }

    private record ReserveLine(String sku, int quantity) {
    }

    private record ReservationResponse(UUID reservationId, UUID orderId, String status) {
    }

    private record ChargeRequest(UUID orderId, BigDecimal amount, String currency) {
    }

    private record PaymentResponse(UUID paymentId, UUID orderId, String status) {
    }
}
