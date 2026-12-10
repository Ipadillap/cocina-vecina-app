package cl.udec.cocinavecina.components;

import cl.udec.cocinavecina.dto.Auth;
import cl.udec.cocinavecina.model.AppUser;
import cl.udec.cocinavecina.model.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Duration;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TokenIssuerTest {
    private static final Duration TTL = Duration.ofMinutes(15);

    @Mock
    JwtEncoder encoder;

    private TokenIssuer issuer;

    @BeforeEach
    void setUp() {
        issuer = new TokenIssuer(encoder, TTL);
        when(encoder.encode(any(JwtEncoderParameters.class)))
            .thenReturn(Jwt.withTokenValue("signed").header("alg", "HS256").subject("1").build());
    }

    private static AppUser user(Role role, boolean verified) {
        return AppUser.builder()
            .id(42L)
            .role(role)
            .verifiedAt(verified ? OffsetDateTime.now() : null)
            .build();
    }

    private JwtClaimsSet claims() {
        final ArgumentCaptor<JwtEncoderParameters> captor = ArgumentCaptor.forClass(JwtEncoderParameters.class);
        verify(encoder).encode(captor.capture());
        return captor.getValue().getClaims();
    }

    @Test
    void responseCarriesTokenTtlAndUserData() {
        final Auth.TokenResponse response = issuer.issue(user(Role.BUYER, true), "refresh-1");
        assertThat(response.accessToken()).isEqualTo("signed");
        assertThat(response.expiresInSeconds()).isEqualTo(TTL.toSeconds());
        assertThat(response.userId()).isEqualTo(42L);
        assertThat(response.role()).isEqualTo(Role.BUYER);
        assertThat(response.verified()).isTrue();
        assertThat(response.refreshToken()).isEqualTo("refresh-1");
    }

    @Test
    void unverifiedUserIsReportedAsUnverified() {
        assertThat(issuer.issue(user(Role.BUYER, false), "r").verified()).isFalse();
    }

    @Test
    void claimsHaveSubjectIssuerAndLifetime() {
        issuer.issue(user(Role.BUYER, true), "r");
        final JwtClaimsSet claims = claims();
        assertThat(claims.getSubject()).isEqualTo("42");
        assertThat(claims.getClaims().get("iss").toString()).isEqualTo("cocinavecina");
        assertThat(Duration.between(claims.getIssuedAt(), claims.getExpiresAt())).isEqualTo(TTL);
    }

    @Test
    void sellerAlsoGetsBuyerRole() {
        issuer.issue(user(Role.SELLER, true), "r");
        assertThat(claims().getClaimAsStringList("roles")).containsExactly("SELLER", "BUYER");
    }

    @Test
    void buyerGetsOnlyBuyerRole() {
        issuer.issue(user(Role.BUYER, true), "r");
        assertThat(claims().getClaimAsStringList("roles")).containsExactly("BUYER");
    }

    @Test
    void moderatorGetsOnlyModeratorRole() {
        issuer.issue(user(Role.MODERATOR, true), "r");
        assertThat(claims().getClaimAsStringList("roles")).containsExactly("MODERATOR");
    }
}
