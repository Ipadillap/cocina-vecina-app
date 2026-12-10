package cl.udec.cocinavecina.support;

import cl.udec.cocinavecina.exception.ApiException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

public final class Assertions {
    private Assertions() {
    }

    public static void assertApiError(ThrowingCallable call, int status) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(
                ApiException.class,
                e -> org.assertj.core.api.Assertions.assertThat(e.getResponse().status()).isEqualTo(status)
            );
    }

    public static void assertApiError(ThrowingCallable call, int status, String title) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(ApiException.class, e -> {
                org.assertj.core.api.Assertions.assertThat(e.getResponse().status()).isEqualTo(status);
                org.assertj.core.api.Assertions.assertThat(e.getResponse().title()).isEqualTo(title);
            });
    }
}
