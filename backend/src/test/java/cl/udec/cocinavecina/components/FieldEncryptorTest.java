package cl.udec.cocinavecina.components;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FieldEncryptorTest {
    private static String key(int fill, int length) {
        final byte[] bytes = new byte[length];
        Arrays.fill(bytes, (byte) fill);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private final FieldEncryptor encryptor = new FieldEncryptor(key(7, 32));

    @Test
    void roundTrip() {
        final String plain = "Av. Collao 1202, depto 4 · +56 9 1234 5678 ñandú";
        assertThat(encryptor.decrypt(encryptor.encrypt(plain))).isEqualTo(plain);
    }

    @Test
    void emptyStringRoundTrips() {
        assertThat(encryptor.decrypt(encryptor.encrypt(""))).isEmpty();
    }

    @Test
    void nullPassesThrough() {
        assertThat(encryptor.encrypt(null)).isNull();
        assertThat(encryptor.decrypt(null)).isNull();
    }

    @Test
    void ciphertextDoesNotContainPlaintextAndIsRandomized() {
        final String a = encryptor.encrypt("-36.82701");
        final String b = encryptor.encrypt("-36.82701");
        assertThat(a).doesNotContain("36.82701").isNotEqualTo(b);
    }

    @Test
    void tamperedCiphertextRejected() {
        final byte[] raw = Base64.getDecoder().decode(encryptor.encrypt("secreto"));
        raw[raw.length - 1] ^= 0x01;
        final String tampered = Base64.getEncoder().encodeToString(raw);
        assertThatThrownBy(() -> encryptor.decrypt(tampered)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void differentKeyCannotDecrypt() {
        final FieldEncryptor other = new FieldEncryptor(key(9, 32));
        final String stored = encryptor.encrypt("secreto");
        assertThatThrownBy(() -> other.decrypt(stored)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void keyMustBe32Bytes() {
        final String shortKey = key(1, 16);
        assertThatThrownBy(() -> new FieldEncryptor(shortKey)).isInstanceOf(IllegalStateException.class);
    }
}
