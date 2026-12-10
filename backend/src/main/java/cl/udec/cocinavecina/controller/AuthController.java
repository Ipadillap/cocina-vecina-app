package cl.udec.cocinavecina.controller;

import cl.udec.cocinavecina.dto.Auth;
import cl.udec.cocinavecina.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/v1/auth")
public class AuthController {
    private static final String PAGE = """
        <!doctype html>
        <html lang="es">
        <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>CocinaVecina</title>
        <style>
        body{font-family:system-ui,sans-serif;max-width:28rem;margin:3rem auto;padding:0 1rem;color:#1c1b1f}
        input,button{font:inherit;padding:.6rem;width:100%%;box-sizing:border-box;margin-top:.75rem}
        button{background:#2e7d32;color:#fff;border:0;border-radius:.5rem}
        </style>
        </head>
        <body>
        %s
        </body>
        </html>
        """;

    private static final String VERIFIED_BODY = """
        <h1>Cuenta verificada</h1>
        <p>Ya puedes volver a la app e iniciar sesión.</p>
        """;

    private static final String RESET_BODY = """
        <h1>Nueva contraseña</h1>
        <form id="f">
        <input id="p" type="password" placeholder="Nueva contraseña" autocomplete="new-password" required>
        <button type="submit">Guardar</button>
        </form>
        <p id="m"></p>
        <script>
        const m = document.getElementById('m');
        document.getElementById('f').addEventListener('submit', async (e) => {
          e.preventDefault();
          const token = new URLSearchParams(location.search).get('token');
          const res = await fetch('/v1/auth/reset-password', {
            method: 'POST',
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify({token, password: document.getElementById('p').value})
          });
          if (res.ok) {
            document.getElementById('f').hidden = true;
            m.textContent = 'Contraseña actualizada. Ya puedes volver a la app e iniciar sesión.';
            return;
          }
          const body = await res.json().catch(() => ({}));
          m.textContent = (body.detail || ['No se pudo actualizar la contraseña.']).join(' ');
        });
        </script>
        """;

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Auth.SignUpResponse register(@Valid @RequestBody Auth.SignUpRequest request) {
        return authService.register(request);
    }

    @GetMapping("/verify")
    public ResponseEntity<String> verify(@RequestParam String token) {
        authService.verify(token);
        return html(VERIFIED_BODY);
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgotPassword(@Valid @RequestBody Auth.ForgotPasswordRequest request) {
        authService.forgotPassword(request.email());
    }

    @GetMapping("/reset-password")
    public ResponseEntity<String> resetPasswordPage() {
        return html(RESET_BODY);
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody Auth.ResetPasswordRequest request) {
        authService.resetPassword(request);
    }

    @PostMapping("/login")
    public Auth.TokenResponse login(@Valid @RequestBody Auth.LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public Auth.TokenResponse refresh(@Valid @RequestBody Auth.RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody Auth.RefreshRequest request) {
        authService.logout(request.refreshToken());
    }

    private static ResponseEntity<String> html(String body) {
        return ResponseEntity.ok()
            .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
            .body(PAGE.formatted(body));
    }
}
