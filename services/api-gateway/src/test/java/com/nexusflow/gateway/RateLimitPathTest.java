package com.nexusflow.gateway;

import java.net.InetSocketAddress;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.*;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RateLimitPathTest {
    @ParameterizedTest
    @ValueSource(strings={"/api/auth/login","/api/auth/%6Cogin","/%61pi/auth/login","/api/%61uth/register","/api/auth/login;x=1"})
    @SuppressWarnings("unchecked")
    void encodedCredentialPathsShareTheStrictLimit(String path) {
        var redis=mock(ReactiveStringRedisTemplate.class);
        when(redis.execute(any(RedisScript.class),anyList(),anyList())).thenReturn(Flux.just(31L));
        var filter=new GatewayApplication().requestPolicies(redis,true,false);
        var exchange=MockServerWebExchange.from(MockServerHttpRequest.method(HttpMethod.POST,URI.create(path))
            .cookie(new HttpCookie("nf_access","anything")).remoteAddress(new InetSocketAddress("192.0.2.1",40000)));

        filter.filter(exchange,next->Mono.empty()).block();

        assertEquals(HttpStatus.TOO_MANY_REQUESTS,exchange.getResponse().getStatusCode());
        verify(redis).execute(any(RedisScript.class),eq(List.of("nexusflow:rate:authentication:192.0.2.1")),anyList());
    }
}
