package cl.udec.cocinavecina.service;

import cl.udec.cocinavecina.components.FieldEncryptor;
import cl.udec.cocinavecina.components.TokenIssuer;
import cl.udec.cocinavecina.components.VerificationMailer;
import cl.udec.cocinavecina.dto.Auth;
import cl.udec.cocinavecina.model.AccountStatus;
import cl.udec.cocinavecina.model.AppUser;
import cl.udec.cocinavecina.model.Role;
import cl.udec.cocinavecina.model.VerificationToken;
import cl.udec.cocinavecina.repository.AppUserRepository;
import cl.udec.cocinavecina.repository.VerificationTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;

import static cl.udec.cocinavecina.support.Assertions.assertApiError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceTest {
    @Mock
    AppUserRepository users;
    @Mock
    VerificationTokenRepository verificationTokens;
    @Mock
    ConsentService consentService;
    @Mock
    RefreshTokenService refreshTokens;
    @Mock
    PasswordEncoder encoder;
    @Mock
    FieldEncryptor encryptor;
    @Mock
    TokenIssuer tokenIssuer;
    @Mock
    VerificationMailer mailer;
    @Mock
    AuditService audit;

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(
            users, verificationTokens, consentService, refreshTokens, encoder, encryptor, tokenIssuer, mailer, audit
        );
        when(users.save(any(AppUser.class))).thenAnswer(i -> {
            final AppUser u = i.getArgument(0);
            u.setId(5L);
            return u;
        });
        when(verificationTokens.save(any(VerificationToken.class))).thenAnswer(i -> i.getArgument(0));
        when(encoder.encode(anyString())).thenAnswer(i -> "hash:" + i.getArgument(0));
        when(encryptor.encrypt(any())).thenAnswer(i -> i.getArgument(0) == null ? null : "enc:" + i.getArgument(0));
    }

    private static Auth.SignUpRequest signUp(String email, String name, String phone, Role role) {
        return new Auth.SignUpRequest(
            email, name, "Clave-larga1!", phone, role, true, true, true, false
        );
    }

    private static AppUser user(AccountStatus status) {
        return AppUser.builder()
            .id(5L)
            .email("ana@example.cl")
            .passwordHash("hash:Clave-larga1!")
            .status(status)
            .role(Role.BUYER)
            .build();
    }

    // ---- register

    @Test
    void registerNormalizesDataAndLeavesAccountPendingVerification() {
        final Auth.SignUpResponse response =
            service.register(signUp("  Ana@Example.CL ", "  Ana  ", "+56 9 1234 5678", Role.SELLER));

        final ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        verify(users).save(captor.capture());
        final AppUser saved = captor.getValue();
        assertThat(saved.getEmail()).isEqualTo("ana@example.cl");
        assertThat(saved.getDisplayName()).isEqualTo("Ana");
        assertThat(saved.getStatus()).isEqualTo(AccountStatus.PENDING_VERIFICATION);
        assertThat(saved.getRole()).isEqualTo(Role.SELLER);
        assertThat(saved.getPasswordHash()).isEqualTo("hash:Clave-larga1!").doesNotContain(" ");
        assertThat(saved.getEncryptedPhone()).isEqualTo("enc:+56912345678");
        assertThat(saved.getAdultDeclared()).isTrue();
        assertThat(response.userId()).isEqualTo(5L);
        verify(audit).log(5L, "SIGN_UP", "user", 5L);
    }

    @Test
    void registerSendsAnEmailVerificationLinkWithAFreshToken() {
        service.register(signUp("ana@example.cl", "Ana", null, Role.BUYER));

        final ArgumentCaptor<VerificationToken> captor = ArgumentCaptor.forClass(VerificationToken.class);
        verify(verificationTokens).save(captor.capture());
        final VerificationToken token = captor.getValue();
        assertThat(token.getPurpose()).isEqualTo("EMAIL_VERIFICATION");
        assertThat(token.getToken()).hasSizeGreaterThanOrEqualTo(43);
        assertThat(Duration.between(OffsetDateTime.now(), token.getExpiresAt()))
            .isBetween(Duration.ofHours(23), Duration.ofHours(24));
        verify(mailer).send("ana@example.cl", token.getToken());
        verify(consentService).grantAtSignUp(any(AppUser.class), eq(true), eq(false), any(OffsetDateTime.class));
    }

    @Test
    void registerWithoutPhoneStoresNull() {
        service.register(signUp("ana@example.cl", "Ana", "  ", Role.BUYER));
        final ArgumentCaptor<AppUser> captor = ArgumentCaptor.forClass(AppUser.class);
        verify(users).save(captor.capture());
        assertThat(captor.getValue().getEncryptedPhone()).isNull();
    }

    @Test
    void registerAsModeratorForbidden() {
        assertApiError(() -> service.register(signUp("m@example.cl", "Mod", null, Role.MODERATOR)), 403);
        verify(users, never()).save(any(AppUser.class));
    }

    @Test
    void sellerNeedsAPhone() {
        assertApiError(() -> service.register(signUp("ana@example.cl", "Ana", null, Role.SELLER)), 422);
        assertApiError(() -> service.register(signUp("ana@example.cl", "Ana", "   ", Role.SELLER)), 422);
        verify(users, never()).save(any(AppUser.class));
    }

    @Test
    void duplicateEmailIs409() {
        when(users.existsByEmail("ana@example.cl")).thenReturn(true);
        assertApiError(() -> service.register(signUp("Ana@example.cl", "Ana", null, Role.BUYER)), 409);
        verify(users, never()).save(any(AppUser.class));
    }

    @Test
    void duplicateDisplayNameIs409() {
        when(users.existsByDisplayNameIgnoreCase("Ana")).thenReturn(true);
        assertApiError(() -> service.register(signUp("ana@example.cl", "Ana", null, Role.BUYER)), 409);
    }

    @Test
    void bothConflictsAreReportedTogether() {
        when(users.existsByEmail("ana@example.cl")).thenReturn(true);
        when(users.existsByDisplayNameIgnoreCase("Ana")).thenReturn(true);
        org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> service.register(signUp("ana@example.cl", "Ana", null, Role.BUYER))
        ).isInstanceOfSatisfying(
            cl.udec.cocinavecina.exception.ApiException.class,
            e -> assertThat(e.getResponse().detail()).hasSize(2)
        );
    }

    // ---- verify

    private VerificationToken token(String purpose, OffsetDateTime expiresAt, OffsetDateTime usedAt, AppUser owner) {
        final VerificationToken t = VerificationToken.builder()
            .user(owner)
            .token("tok")
            .purpose(purpose)
            .expiresAt(expiresAt)
            .usedAt(usedAt)
            .build();
        when(verificationTokens.findByTokenAndPurpose("tok", purpose)).thenReturn(Optional.of(t));
        return t;
    }

    @Test
    void verifyActivatesThePendingAccount() {
        final AppUser pending = user(AccountStatus.PENDING_VERIFICATION);
        final VerificationToken t = token("EMAIL_VERIFICATION", OffsetDateTime.now().plusHours(1), null, pending);
        service.verify("tok");
        assertThat(pending.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(pending.getVerifiedAt()).isNotNull();
        assertThat(t.getUsedAt()).isNotNull();
    }

    @Test
    void verifyDoesNotReactivateSuspendedAccounts() {
        final AppUser suspended = user(AccountStatus.SUSPENDED);
        token("EMAIL_VERIFICATION", OffsetDateTime.now().plusHours(1), null, suspended);
        service.verify("tok");
        assertThat(suspended.getStatus()).isEqualTo(AccountStatus.SUSPENDED);
        assertThat(suspended.getVerifiedAt()).isNull();
    }

    @Test
    void verifyRejectsUsedExpiredAndUnknownTokens() {
        token("EMAIL_VERIFICATION", OffsetDateTime.now().plusHours(1), OffsetDateTime.now(), user(AccountStatus.PENDING_VERIFICATION));
        assertApiError(() -> service.verify("tok"), 409);

        token("EMAIL_VERIFICATION", OffsetDateTime.now().minusSeconds(1), null, user(AccountStatus.PENDING_VERIFICATION));
        assertApiError(() -> service.verify("tok"), 409);

        assertApiError(() -> service.verify("otro"), 409);
    }

    // ---- login

    @Test
    void loginIssuesAccessAndRefreshTokens() {
        final AppUser active = user(AccountStatus.ACTIVE);
        when(users.findByEmail("ana@example.cl")).thenReturn(Optional.of(active));
        when(encoder.matches("Clave-larga1!", "hash:Clave-larga1!")).thenReturn(true);
        when(refreshTokens.start(active)).thenReturn("refresh-1");
        final Auth.TokenResponse expected = new Auth.TokenResponse("a", 900, 5L, Role.BUYER, true, "refresh-1");
        when(tokenIssuer.issue(active, "refresh-1")).thenReturn(expected);

        final Auth.TokenResponse response = service.login(new Auth.LoginRequest(" Ana@Example.cl ", "Clave-larga1!"));

        assertThat(response).isSameAs(expected);
        verify(audit).log(5L, "LOGIN", "user", 5L);
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveTheSame401() {
        when(users.findByEmail("ana@example.cl")).thenReturn(Optional.of(user(AccountStatus.ACTIVE)));
        when(encoder.matches(anyString(), anyString())).thenReturn(false);

        assertApiError(() -> service.login(new Auth.LoginRequest("ana@example.cl", "mala")), 401, "No autenticado");
        assertApiError(() -> service.login(new Auth.LoginRequest("nadie@example.cl", "x")), 401, "No autenticado");
        verify(refreshTokens, never()).start(any(AppUser.class));
    }

    @Test
    void pendingAccountCannotLogIn() {
        when(users.findByEmail("ana@example.cl")).thenReturn(Optional.of(user(AccountStatus.PENDING_VERIFICATION)));
        when(encoder.matches(anyString(), anyString())).thenReturn(true);
        assertApiError(() -> service.login(new Auth.LoginRequest("ana@example.cl", "x")), 403);
    }

    @Test
    void suspendedOrDeletedAccountsCannotLogIn() {
        when(encoder.matches(anyString(), anyString())).thenReturn(true);
        for (final AccountStatus status :
            new AccountStatus[] {AccountStatus.SUSPENDED, AccountStatus.DELETED, AccountStatus.PENDING_DELETION}) {
            when(users.findByEmail("ana@example.cl")).thenReturn(Optional.of(user(status)));
            assertApiError(() -> service.login(new Auth.LoginRequest("ana@example.cl", "x")), 403);
        }
        verify(refreshTokens, never()).start(any(AppUser.class));
    }

    // ---- forgot / reset password

    @Test
    void forgotPasswordForActiveAccountSendsAOneHourLink() {
        when(users.findByEmail("ana@example.cl")).thenReturn(Optional.of(user(AccountStatus.ACTIVE)));
        service.forgotPassword(" Ana@example.cl ");

        final ArgumentCaptor<VerificationToken> captor = ArgumentCaptor.forClass(VerificationToken.class);
        verify(verificationTokens).save(captor.capture());
        assertThat(captor.getValue().getPurpose()).isEqualTo("PASSWORD_RESET");
        assertThat(Duration.between(OffsetDateTime.now(), captor.getValue().getExpiresAt()))
            .isBetween(Duration.ofMinutes(59), Duration.ofMinutes(60));
        verify(mailer).sendPasswordReset("ana@example.cl", captor.getValue().getToken());
    }

    @Test
    void forgotPasswordRevealsNothingForUnknownOrInactiveAccounts() {
        when(users.findByEmail("susp@example.cl")).thenReturn(Optional.of(user(AccountStatus.SUSPENDED)));
        assertThatCode(() -> service.forgotPassword("nadie@example.cl")).doesNotThrowAnyException();
        assertThatCode(() -> service.forgotPassword("susp@example.cl")).doesNotThrowAnyException();
        verify(mailer, never()).sendPasswordReset(anyString(), anyString());
        verify(verificationTokens, never()).save(any(VerificationToken.class));
    }

    @Test
    void resetPasswordChangesHashAndRevokesAllSessions() {
        final AppUser active = user(AccountStatus.ACTIVE);
        final VerificationToken t = token("PASSWORD_RESET", OffsetDateTime.now().plusMinutes(30), null, active);

        service.resetPassword(new Auth.ResetPasswordRequest("tok", "Nueva-clave9!"));

        assertThat(active.getPasswordHash()).isEqualTo("hash:Nueva-clave9!");
        assertThat(t.getUsedAt()).isNotNull();
        verify(refreshTokens).revokeAll(5L);
        verify(audit).log(5L, "PASSWORD_RESET", "user", 5L);
    }

    @Test
    void resetPasswordRejectsUsedExpiredAndWrongPurposeTokens() {
        token("PASSWORD_RESET", OffsetDateTime.now().plusMinutes(30), OffsetDateTime.now(), user(AccountStatus.ACTIVE));
        assertApiError(() -> service.resetPassword(new Auth.ResetPasswordRequest("tok", "Nueva-clave9!")), 409);

        token("PASSWORD_RESET", OffsetDateTime.now().minusSeconds(1), null, user(AccountStatus.ACTIVE));
        assertApiError(() -> service.resetPassword(new Auth.ResetPasswordRequest("tok", "Nueva-clave9!")), 409);

        // un token de verificación de correo no sirve para restablecer la clave
        when(verificationTokens.findByTokenAndPurpose("tok", "PASSWORD_RESET")).thenReturn(Optional.empty());
        assertApiError(() -> service.resetPassword(new Auth.ResetPasswordRequest("tok", "Nueva-clave9!")), 409);
        verify(refreshTokens, never()).revokeAll(any());
    }

    @Test
    void resetPasswordForInactiveAccountIs403() {
        token("PASSWORD_RESET", OffsetDateTime.now().plusMinutes(30), null, user(AccountStatus.SUSPENDED));
        assertApiError(() -> service.resetPassword(new Auth.ResetPasswordRequest("tok", "Nueva-clave9!")), 403);
        verify(refreshTokens, never()).revokeAll(any());
    }

    // ---- delegation

    @Test
    void refreshAndLogoutDelegateToRefreshTokenService() {
        final Auth.TokenResponse expected = new Auth.TokenResponse("a", 900, 5L, Role.BUYER, true, "r2");
        when(refreshTokens.rotate("r1")).thenReturn(expected);
        assertThat(service.refresh("r1")).isSameAs(expected);
        service.logout("r1");
        verify(refreshTokens).logout("r1");
    }
}
