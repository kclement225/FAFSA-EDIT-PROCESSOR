package com.example.fafsa.edits.api;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.FilterChain;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

    @Test
    void requestIdIsInMdcDuringTheRequestAndRemovedAfter() throws Exception {
        var seen = new AtomicReference<String>();
        FilterChain chain = (req, res) -> seen.set(MDC.get("requestId"));
        var response = new MockHttpServletResponse();
        var request = new MockHttpServletRequest();
        request.addHeader("X-Request-Id", "req-1");

        new RequestIdFilter().doFilter(request, response, chain);

        assertThat(seen.get()).isEqualTo("req-1");
        assertThat(MDC.get("requestId")).isNull();
        assertThat(response.getHeader("X-Request-Id")).isEqualTo("req-1");
    }

    @Test
    void mdcIsClearedEvenWhenTheChainThrows() {
        FilterChain chain = (req, res) -> { throw new java.io.IOException("boom"); };
        try {
            new RequestIdFilter().doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), chain);
        } catch (Exception expected) {
            // expected
        }
        assertThat(MDC.get("requestId")).isNull();
    }
}
