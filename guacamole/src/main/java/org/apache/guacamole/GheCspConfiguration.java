/* SPDX-License-Identifier: Apache-2.0 */
package org.apache.guacamole;

import org.apache.guacamole.environment.Environment;
import org.apache.guacamole.properties.BooleanGuacamoleProperty;
import org.apache.guacamole.properties.StringGuacamoleProperty;

/** Immutable startup configuration for CSP observation. */
final class GheCspConfiguration {

    static final String ATTRIBUTE = GheCspConfiguration.class.getName();
    static final String HEADER = "Content-Security-Policy-Report-Only";
    private final String policy;

    private GheCspConfiguration(String policy) {
        this.policy = policy;
    }

    private static boolean flag(Environment env, String name, boolean fallback)
            throws GuacamoleException {
        return env.getProperty(new BooleanGuacamoleProperty() {
            @Override
            public String getName() { return "ghe-csp-" + name; }
        }, fallback);
    }

    private static String source(Environment env, String name, String fallback)
            throws GuacamoleException {
        return env.getProperty(new StringGuacamoleProperty() {
            @Override
            public String getName() { return "ghe-csp-" + name; }
        }, fallback);
    }

    static GheCspConfiguration load(Environment env) throws GuacamoleException {
        if (!flag(env, "enabled", false))
            return new GheCspConfiguration(null);
        if (!flag(env, "report-only", false))
            throw new GuacamoleServerException("GHE CSP enforcement is not available in this increment.");
        for (String feature : new String[] {"script-nonce-enabled", "strict-dynamic",
                "trusted-types-enabled", "reporting-enabled"}) {
            if (flag(env, feature, false))
                throw new GuacamoleServerException("Unsupported GHE CSP feature: " + feature);
        }
        if (!"'none'".equals(source(env, "script-src-attr", "'none'")))
            throw new GuacamoleServerException("GHE script-src-attr must be 'none'.");
        GheCspPolicy builder = new GheCspPolicy((name, fallback) -> source(env, name, fallback));
        return new GheCspConfiguration(builder.render(
                flag(env, "unsafe-eval", false), flag(env, "wasm-unsafe-eval", false),
                flag(env, "unsafe-inline-scripts", false), flag(env, "unsafe-inline-styles", true),
                flag(env, "upgrade-insecure-requests", true)));
    }

    String getPolicy() {
        return policy;
    }
}
