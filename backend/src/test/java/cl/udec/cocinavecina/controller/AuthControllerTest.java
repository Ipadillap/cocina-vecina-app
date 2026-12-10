package cl.udec.cocinavecina.controller;

import cl.udec.cocinavecina.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AuthControllerTest {
    private final AuthService authService = mock(AuthService.class);
    private final AuthController controller = new AuthController(authService);

    @Test
    void verifyReturnsTheHtmlPage() {
        final ResponseEntity<String> response = controller.verify("tok");

        verify(authService).verify("tok");
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getContentType().toString()).startsWith("text/html");
        assertThat(response.getBody()).contains("Cuenta verificada").contains("width:100%;");
    }

    @Test
    void resetPasswordPageRenders() {
        final ResponseEntity<String> response = controller.resetPasswordPage();

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).contains("Nueva contraseña").contains("width:100%;");
    }
}
