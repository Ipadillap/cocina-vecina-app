package cl.udec.cocinavecina.config;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class SearchRateLimitFilterTest {
    private final FilterChain chain = mock(FilterChain.class);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletResponse call(SearchRateLimitFilter filter, String uri, String ip) throws Exception {
        final MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);
        request.setRemoteAddr(ip);
        final MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response;
    }

    @Test
    void requestsOverTheLimitGet429() throws Exception {
        final SearchRateLimitFilter filter = new SearchRateLimitFilter(3);
        for (int i = 0; i < 3; i++) {
            assertThat(call(filter, "/v1/offers/nearby", "10.0.0.1").getStatus()).isEqualTo(200);
        }
        final MockHttpServletResponse blocked = call(filter, "/v1/offers/nearby", "10.0.0.1");
        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(blocked.getContentType()).startsWith("application/json");
        assertThat(blocked.getContentAsString(StandardCharsets.UTF_8)).contains("Demasiadas búsquedas");
        verify(chain, times(3)).doFilter(any(), any());
    }

    @Test
    void otherPathsAreNotLimited() throws Exception {
        final SearchRateLimitFilter filter = new SearchRateLimitFilter(1);
        for (int i = 0; i < 10; i++) {
            assertThat(call(filter, "/v1/offers/5", "10.0.0.1").getStatus()).isEqualTo(200);
        }
        verify(chain, times(10)).doFilter(any(), any());
    }

    @Test
    void anonymousClientsAreCountedByIp() throws Exception {
        final SearchRateLimitFilter filter = new SearchRateLimitFilter(1);
        assertThat(call(filter, "/v1/offers/nearby", "10.0.0.1").getStatus()).isEqualTo(200);
        assertThat(call(filter, "/v1/offers/nearby", "10.0.0.2").getStatus()).isEqualTo(200);
        assertThat(call(filter, "/v1/offers/nearby", "10.0.0.1").getStatus()).isEqualTo(429);
    }

    @Test
    void authenticatedUsersAreCountedByUserNotByIp() throws Exception {
        final SearchRateLimitFilter filter = new SearchRateLimitFilter(1);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("7", null));
        assertThat(call(filter, "/v1/offers/nearby", "10.0.0.1").getStatus()).isEqualTo(200);
        assertThat(call(filter, "/v1/offers/nearby", "10.0.0.9").getStatus()).isEqualTo(429);

        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("8", null));
        assertThat(call(filter, "/v1/offers/nearby", "10.0.0.1").getStatus()).isEqualTo(200);
    }

    @Test
    void blockedRequestDoesNotReachTheChain() throws Exception {
        final SearchRateLimitFilter filter = new SearchRateLimitFilter(0);
        assertThat(call(filter, "/v1/offers/nearby", "10.0.0.1").getStatus()).isEqualTo(429);
        verify(chain, never()).doFilter(any(), any());
    }
}
