package com.taskflow.shared.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** Plain unit test: the guard is a constructor check, so no Spring context is needed. */
class ProdSecretCheckTest {

    @Test
    void rejectsTheDevelopmentPlaceholder() {
        assertThatThrownBy(() -> new ProdSecretCheck(ProdSecretCheck.PLACEHOLDER))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("placeholder");
    }

    @Test
    void rejectsAShortSecret() {
        assertThatThrownBy(() -> new ProdSecretCheck("too-short"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("shorter");
    }

    @Test
    void rejectsABlankSecret() {
        assertThatThrownBy(() -> new ProdSecretCheck("   "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("empty");
    }

    @Test
    void acceptsARealLengthSecret() {
        assertThatCode(() -> new ProdSecretCheck("0123456789abcdef0123456789abcdef0123456789"))
                .doesNotThrowAnyException();
    }
}
