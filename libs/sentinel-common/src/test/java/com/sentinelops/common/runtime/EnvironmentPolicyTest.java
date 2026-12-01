package com.sentinelops.common.runtime;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EnvironmentPolicyTest {

    @Test
    void localProfileMayOmitAnExplicitEnvironment() {
        assertThatCode(() -> EnvironmentPolicy.assertSafe(Set.of("local"), "unset"))
                .doesNotThrowAnyException();
    }

    @Test
    void testProfileMayOmitAnExplicitEnvironment() {
        assertThatCode(() -> EnvironmentPolicy.assertSafe(Set.of("test"), null))
                .doesNotThrowAnyException();
    }

    @Test
    void productionMustNameItsEnvironment() {
        assertThatThrownBy(() -> EnvironmentPolicy.assertSafe(Set.of("prod"), "unset"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SENTINELOPS_ENV");
    }

    @Test
    void localProfileCannotBeMarkedProduction() {
        assertThatThrownBy(() -> EnvironmentPolicy.assertSafe(Set.of("local"), "prod"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("local");
    }

    @Test
    void productionProfileCannotBeMarkedLocal() {
        assertThatThrownBy(() -> EnvironmentPolicy.assertSafe(Set.of("prod"), "local"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("prod");
    }
}
