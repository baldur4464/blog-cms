package de.patrick.schmidt.blogcms.theme;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class SemVerTest {

    private static SemVer v(String s) {
        return SemVer.parse(s).orElseThrow();
    }

    @Test
    void parsesAndComparesVersions() {
        assertThat(SemVer.isValid("1.2.3")).isTrue();
        assertThat(SemVer.isValid("1.2")).isFalse();
        assertThat(SemVer.isValid("01.2.3")).isFalse();
        assertThat(v("1.10.0").isGreaterThan(v("1.9.9"))).isTrue();
        assertThat(v("2.0.0").isGreaterThan(v("2.0.0-beta.1"))).isTrue();
        assertThat(v("1.0.0+build.5").compareTo(v("1.0.0"))).isZero();
    }

    @ParameterizedTest
    @CsvSource({
            "2.0.0, >=2.0.0, true",
            "1.9.9, >=2.0.0, false",
            "2.5.0, '>=2.0.0 <3.0.0', true",
            "3.0.0, '>=2.0.0 <3.0.0', false",
            "2.4.1, ^2.1, true",
            "3.0.0, ^2.1, false",
            "0.3.5, ^0.3.1, true",
            "0.4.0, ^0.3.1, false",
            "2.1.9, ~2.1.0, true",
            "2.2.0, ~2.1.0, false",
            "4.1.0, '^1.0 || ^4', true",
            "2.3.7, 2.3, true",
            "2.0.0-SNAPSHOT, >=2.0.0, false",
    })
    void satisfiesRanges(String version, String range, boolean expected) {
        assertThat(v(version).satisfies(range)).isEqualTo(expected);
    }

    @Test
    void rejectsInvalidRanges() {
        assertThat(SemVer.isValidRange(">=2.0.0")).isTrue();
        assertThat(SemVer.isValidRange("")).isFalse();
        assertThat(SemVer.isValidRange("newest")).isFalse();
        assertThat(SemVer.isValidRange(">=2.0.0 ||")).isFalse();
    }
}
