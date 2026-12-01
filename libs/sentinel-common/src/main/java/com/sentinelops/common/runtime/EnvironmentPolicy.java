package com.sentinelops.common.runtime;

import java.util.Locale;
import java.util.Set;

/**
 * Fails closed when a service is started without an explicit environment,
 * and refuses the local profile in production.
 */
public final class EnvironmentPolicy {

    private EnvironmentPolicy() {
    }

    public static void assertSafe(Set<String> activeProfiles, String environment) {
        String env = environment == null ? "unset" : environment.trim().toLowerCase(Locale.ROOT);
        boolean local = activeProfiles.contains("local");
        boolean test = activeProfiles.contains("test");
        boolean prod = activeProfiles.contains("prod");

        if ("prod".equals(env) && local) {
            throw new IllegalStateException(
                    "Refusing to start: spring profile 'local' cannot be combined with SENTINELOPS_ENV=prod.");
        }
        if ("local".equals(env) && prod) {
            throw new IllegalStateException(
                    "Refusing to start: spring profile 'prod' cannot be combined with SENTINELOPS_ENV=local.");
        }
        if (("unset".equals(env) || env.isEmpty()) && !local && !test) {
            throw new IllegalStateException(
                    "Refusing to start: set SENTINELOPS_ENV explicitly when not using the local or test profile.");
        }
    }
}
