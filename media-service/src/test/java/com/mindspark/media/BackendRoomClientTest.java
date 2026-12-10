package com.mindspark.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

import com.mindspark.media.client.BackendRoomClient;
import com.mindspark.media.client.BackendRoomFeignClient;
import com.mindspark.media.dto.RoomAccessResponse;
import com.mindspark.media.exception.RoomForbiddenException;
import com.mindspark.media.exception.RoomNotFoundException;

import feign.FeignException;
import feign.Request;
import feign.RetryableException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;

@SpringBootTest
@ActiveProfiles("test")
@Import(BackendRoomClientTest.TestConfig.class)
class BackendRoomClientTest {

    @TestConfiguration
    static class TestConfig {
        @Bean
        JwtDecoder jwtDecoder() {
            return token -> null;
        }
    }

    @Autowired
    private BackendRoomClient backendRoomClient;

    @MockitoBean
    private BackendRoomFeignClient feignClient;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    private CircuitBreaker circuitBreaker;

    @BeforeEach
    void setup() {
        reset(feignClient);
        circuitBreaker = circuitBreakerRegistry.circuitBreaker("backendRoomAccess");
        circuitBreaker.reset();
    }

    private Request dummyRequest() {
        return Request.create(Request.HttpMethod.GET, "/internal/rooms/r1/access/u1",
                Collections.emptyMap(), null, StandardCharsets.UTF_8, null);
    }

    @Test
    void fetchRoomAccess_success_returnsResponseAndDefaultsAnonymous() {
        UUID roomUuid = UUID.randomUUID();
        RoomAccessResponse expected = new RoomAccessResponse(roomUuid, true, false, false);
        when(feignClient.fetchRoomAccess(roomUuid.toString(), "anonymous", "mindspark-internal-dev-key"))
                .thenReturn(expected);

        RoomAccessResponse actual = backendRoomClient.fetchRoomAccess(roomUuid.toString(), null);

        assertThat(actual).isEqualTo(expected);
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void fetchRoomAccess_notFound_throwsRoomNotFoundAndDoesNotTripCircuitBreaker() {
        when(feignClient.fetchRoomAccess(anyString(), anyString(), anyString()))
                .thenThrow(new FeignException.NotFound("Not Found", dummyRequest(), null, Collections.emptyMap()));

        for (int i = 0; i < 6; i++) {
            assertThatThrownBy(() -> backendRoomClient.fetchRoomAccess("room-404", "user-1"))
                    .isInstanceOf(RoomNotFoundException.class);
        }

        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void fetchRoomAccess_forbidden_throwsRoomForbiddenAndDoesNotTripCircuitBreaker() {
        when(feignClient.fetchRoomAccess(anyString(), anyString(), anyString()))
                .thenThrow(new FeignException.Forbidden("Forbidden", dummyRequest(), null, Collections.emptyMap()));

        for (int i = 0; i < 6; i++) {
            assertThatThrownBy(() -> backendRoomClient.fetchRoomAccess("room-403", "user-1"))
                    .isInstanceOf(RoomForbiddenException.class);
        }

        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void fetchRoomAccess_connectionFailures_tripsCircuitBreakerAndInvokesFallback() {
        when(feignClient.fetchRoomAccess(anyString(), anyString(), anyString()))
                .thenThrow(new RetryableException(-1, "Connection refused", Request.HttpMethod.GET, (Long) null, dummyRequest()));

        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> backendRoomClient.fetchRoomAccess("room-1", "user-1"))
                    .isInstanceOf(ResponseStatusException.class)
                    .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                    .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        }

        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        // Next call while OPEN must short-circuit via fallback without invoking Feign
        reset(feignClient);
        assertThatThrownBy(() -> backendRoomClient.fetchRoomAccess("room-1", "user-1"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        verifyNoInteractions(feignClient);

        // Verify recovery via half-open -> closed transition
        circuitBreaker.transitionToHalfOpenState();
        RoomAccessResponse ok = new RoomAccessResponse(UUID.randomUUID(), true, true, false);
        when(feignClient.fetchRoomAccess("room-1", "user-1", "mindspark-internal-dev-key")).thenReturn(ok);

        for (int i = 0; i < 3; i++) {
            assertThat(backendRoomClient.fetchRoomAccess("room-1", "user-1")).isEqualTo(ok);
        }
        verify(feignClient, times(3)).fetchRoomAccess("room-1", "user-1", "mindspark-internal-dev-key");
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }
}
