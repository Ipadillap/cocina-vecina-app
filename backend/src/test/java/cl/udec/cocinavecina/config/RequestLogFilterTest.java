package cl.udec.cocinavecina.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class RequestLogFilterTest {
    private final RequestLogFilter filter = new RequestLogFilter();

    @Test
    void passesTheRequestThrough() throws Exception {
        final FilterChain chain = mock(FilterChain.class);
        final MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(new MockHttpServletRequest("GET", "/v1/offers/nearby"), response, chain);
        verify(chain).doFilter(any(), any());
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void doesNotSwallowExceptions() throws Exception {
        final FilterChain chain = mock(FilterChain.class);
        doThrow(new ServletException("boom")).when(chain).doFilter(any(), any());
        assertThatThrownBy(() -> filter.doFilter(
            new MockHttpServletRequest("GET", "/v1/auth/verify"), new MockHttpServletResponse(), chain
        )).isInstanceOf(ServletException.class);
    }
}
