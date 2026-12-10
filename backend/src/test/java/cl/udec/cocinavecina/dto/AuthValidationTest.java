package cl.udec.cocinavecina.dto;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class AuthValidationTest {
    private static final Pattern EMAIL = Pattern.compile(Auth.EMAIL_REGEX);
    private static final Pattern PASSWORD = Pattern.compile(Auth.PASSWORD_REGEX);
    private static final Pattern PHONE = Pattern.compile(Auth.CHILE_MOBILE_REGEX);

    @ParameterizedTest
    @ValueSource(strings = {"ana@example.cl", "a.b+c@sub.example.com", "ANA_1@Example.CL"})
    void validEmails(String email) {
        assertThat(EMAIL.matcher(email).matches()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ana@", "ana@example", "@example.cl", "ana example@x.cl", "ana@x.c", ""})
    void invalidEmails(String email) {
        assertThat(EMAIL.matcher(email).matches()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Clave-larga1!", "Abcdefgh1@", "Zz9#zzzzzzzz"})
    void validPasswords(String password) {
        assertThat(PASSWORD.matcher(password).matches()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "clavelarga1!", "CLAVELARGA1!", "Clavelarga!!", "Clavelarga12", "Cl1!", "Clave larga1!",
        "Aa1!aaaaa"
    })
    void invalidPasswords(String password) {
        assertThat(PASSWORD.matcher(password).matches()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"+56912345678", "+56 9 1234 5678", "912345678", "56912345678", "9 1234 5678"})
    void validPhones(String phone) {
        assertThat(PHONE.matcher(phone).matches()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"+56812345678", "12345678", "+5691234567", "+56 9 1234 56789", "abc"})
    void invalidPhones(String phone) {
        assertThat(PHONE.matcher(phone).matches()).isFalse();
    }
}
