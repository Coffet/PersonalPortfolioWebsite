package com.portfolio.studio.storage;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ObjectKeyValidatorTests {

    @Test
    void acceptsValidNestedKeyAndNormalizesBackslashes() {
        assertThat(ObjectKeyValidator.parse("gallery/sample-1_a.png")).contains("gallery/sample-1_a.png");
        assertThat(ObjectKeyValidator.parse("projects\\PJKT_1_img\\hero.webp"))
            .contains("projects/PJKT_1_img/hero.webp");
    }

    @Test
    void rejectsTraversalLeadingSlashAndMalformedKeys() {
        assertThat(ObjectKeyValidator.parse("")).isEmpty();
        assertThat(ObjectKeyValidator.parse("/gallery/sample.png")).isEmpty();
        assertThat(ObjectKeyValidator.parse("gallery/")).isEmpty();
        assertThat(ObjectKeyValidator.parse("gallery//sample.png")).isEmpty();
        assertThat(ObjectKeyValidator.parse("../secret.txt")).isEmpty();
        assertThat(ObjectKeyValidator.parse("gallery/../secret.txt")).isEmpty();
        assertThat(ObjectKeyValidator.parse("gallery/has space.png")).isEmpty();

        assertThatThrownBy(() -> ObjectKeyValidator.requireValid("../bad.png"))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
