package cl.udec.cocinavecina.exception;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApiExceptionTest {
    @Test
    void factoriesMapToExpectedStatusAndTitle() {
        assertThat(ApiException.badRequest("x").getResponse().status()).isEqualTo(400);
        assertThat(ApiException.unauthorized("x").getResponse().status()).isEqualTo(401);
        assertThat(ApiException.forbidden("x").getResponse().status()).isEqualTo(403);
        assertThat(ApiException.notFound("x").getResponse().status()).isEqualTo(404);
        assertThat(ApiException.conflict("x").getResponse().status()).isEqualTo(409);
        assertThat(ApiException.invalid("x").getResponse().status()).isEqualTo(422);
        assertThat(ApiException.rule("RB-1", "x").getResponse().status()).isEqualTo(422);
        assertThat(ApiException.rule("RB-1", "x").getResponse().title()).isEqualTo("RB-1");
        assertThat(ApiException.notFound("x").getResponse().title()).isEqualTo("No encontrado");
    }

    @Test
    void detailKeepsEachMessageAndMessageJoinsThem() {
        final ApiException e = ApiException.conflict("uno", "dos");
        assertThat(e.getResponse().detail()).containsExactly("uno", "dos");
        assertThat(e.getMessage()).isEqualTo("uno dos");
    }
}
