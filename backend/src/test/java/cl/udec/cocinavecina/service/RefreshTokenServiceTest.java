package cl.udec.cocinavecina.service;

import cl.udec.cocinavecina.components.TokenIssuer;
import cl.udec.cocinavecina.dto.Auth;
import cl.udec.cocinavecina.model.AccountStatus;
import cl.udec.cocinavecina.model.AppUser;
import cl.udec.cocinavecina.model.RefreshToken;
import cl.udec.cocinavecina.model.Role;
import cl.udec.cocinavecina.repository.RefreshTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.Optional;

import static cl.udec.cocinavecina.support.Assertions.assertApiError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RefreshTokenServiceTest {
    private static final Duration TTL = Duration.ofDays(30);

    @Mock
    RefreshTokenRepository tokens;
    @Mock
    TokenIssuer issuer;
    @Mock
    AuditService audit;

    private RefreshTokenService service;
    private AppUser user;

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService(tokens, issuer, audit, TTL);
        user = AppUser.builder().id(5L).role(Role.BUYER).status(AccountStatus.ACTIVE).build();
        when(issuer.issue(any(AppUser.class), any(String.class)))
            .thenAnswer(i -> new Auth.TokenResponse("access", 900, 5L, Role.BUYER, true, i.getArgument(1)));
    }

    private static String sha256(String raw) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
    }

    private RefreshToken stored(String raw, String family, OffsetDateTime expiresAt, OffsetDateTime revokedAt)
        throws Exception {
        final RefreshToken token = RefreshToken.builder()
            .user(user)
            .familyId(family)
            .tokenHash(sha256(raw))
            .createdAt(OffsetDateTime.now().minusDays(1))
            .expiresAt(expiresAt)
            .revokedAt(revokedAt)
            .build();
        when(tokens.lockByTokenHash(sha256(raw))).thenReturn(Optional.of(token));
        when(tokens.findByTokenHash(sha256(raw))).thenReturn(Optional.of(token));
        return token;
    }

    @Test
    void startStoresOnlyTheHashOfAnOpaqueToken() throws Exception {
        final String raw = service.start(user);
        final ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(tokens).save(captor.capture());
        final RefreshToken saved = captor.getValue();
        assertThat(raw).hasSizeGreaterThanOrEqualTo(43);
        assertThat(saved.getTokenHash()).isEqualTo(sha256(raw)).isNotEqualTo(raw);
        assertThat(saved.getFamilyId()).isNotBlank();
        assertThat(saved.getUser()).isSameAs(user);
        assertThat(saved.getRevokedAt()).isNull();
        assertThat(Duration.between(saved.getCreatedAt(), saved.getExpiresAt())).isEqualTo(TTL);
    }

    @Test
    void everyStartedSessionGetsItsOwnTokenAndFamily() {
        final String a = service.start(user);
        final String b = service.start(user);
        assertThat(a).isNotEqualTo(b);
        final ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(tokens, org.mockito.Mockito.times(2)).save(captor.capture());
        assertThat(captor.getAllValues().get(0).getFamilyId()).isNotEqualTo(captor.getAllValues().get(1).getFamilyId());
    }

    @Test
    void rotateRevokesTheOldTokenAndKeepsTheFamily() throws Exception {
        final RefreshToken current = stored("old", "fam-1", OffsetDateTime.now().plusDays(10), null);

        final Auth.TokenResponse response = service.rotate("old");

        assertThat(current.getRevokedAt()).isNotNull();
        final ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(tokens).save(captor.capture());
        final RefreshToken next = captor.getValue();
        assertThat(next.getFamilyId()).isEqualTo("fam-1");
        assertThat(next.getTokenHash()).isNotEqualTo(sha256("old"));
        assertThat(response.refreshToken()).isNotEqualTo("old");
        assertThat(sha256(response.refreshToken())).isEqualTo(next.getTokenHash());
        verify(audit).log(5L, "TOKEN_REFRESHED", "user", 5L);
    }

    @Test
    void unknownTokenIs401() {
        assertApiError(() -> service.rotate("desconocido"), 401);
        verify(tokens, never()).save(any(RefreshToken.class));
    }

    @Test
    void reusingARevokedTokenRevokesTheWholeFamily() throws Exception {
        stored("stolen", "fam-2", OffsetDateTime.now().plusDays(10), OffsetDateTime.now().minusMinutes(5));

        assertApiError(() -> service.rotate("stolen"), 401);

        verify(tokens).revokeFamily(eq("fam-2"), any(OffsetDateTime.class));
        verify(audit).log(5L, "REFRESH_TOKEN_REUSED", "user", 5L);
        verify(tokens, never()).save(any(RefreshToken.class));
    }

    @Test
    void expiredTokenIs401WithoutRevokingTheFamily() throws Exception {
        stored("viejo", "fam-3", OffsetDateTime.now().minusSeconds(1), null);
        assertApiError(() -> service.rotate("viejo"), 401);
        verify(tokens, never()).revokeFamily(any(), any());
    }

    @Test
    void inactiveAccountIs403AndRevokesTheFamily() throws Exception {
        user.setStatus(AccountStatus.SUSPENDED);
        stored("tok", "fam-4", OffsetDateTime.now().plusDays(1), null);
        assertApiError(() -> service.rotate("tok"), 403);
        verify(tokens).revokeFamily(eq("fam-4"), any(OffsetDateTime.class));
        verify(tokens, never()).save(any(RefreshToken.class));
    }

    @Test
    void logoutRevokesTheFamilyOfAKnownToken() throws Exception {
        stored("tok", "fam-5", OffsetDateTime.now().plusDays(1), null);
        service.logout("tok");
        verify(tokens).revokeFamily(eq("fam-5"), any(OffsetDateTime.class));
        verify(audit).log(5L, "LOGOUT", "user", 5L);
    }

    @Test
    void logoutWithUnknownTokenDoesNothing() {
        service.logout("nada");
        verify(tokens, never()).revokeFamily(any(), any());
    }

    @Test
    void revokeAllAndPurgeDelegateToTheRepository() {
        when(tokens.deleteExpired(any(OffsetDateTime.class))).thenReturn(4);
        service.revokeAll(5L);
        verify(tokens).revokeAllByUser(eq(5L), any(OffsetDateTime.class));
        assertThat(service.purgeExpired()).isEqualTo(4);
    }
}
