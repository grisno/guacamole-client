/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.apache.guacamole;

import org.apache.guacamole.environment.Environment;
import org.apache.guacamole.properties.BooleanGuacamoleProperty;

/**
 * Immutable configuration of the first GHE CSP observation increment.
 * Enforcement is intentionally unavailable until frontend compatibility
 * has been established.
 */
final class GheCspConfiguration {

    static final String ATTRIBUTE = GheCspConfiguration.class.getName();
    static final String HEADER = "Content-Security-Policy-Report-Only";

    private final String policy;

    private static BooleanGuacamoleProperty property(final String name) {
        return new BooleanGuacamoleProperty() {
            @Override
            public String getName() {
                return name;
            }
        };
    }

    static GheCspConfiguration load(Environment environment)
            throws GuacamoleException {
        // Disabled modules must not evaluate inactive subordinate settings.
        if (!environment.getProperty(property("ghe-csp-enabled"), false))
            return new GheCspConfiguration(false, false, false, false, true);

        return new GheCspConfiguration(
                true,
                environment.getProperty(property("ghe-csp-report-only"), false),
                environment.getProperty(property("ghe-csp-unsafe-eval"), false),
                environment.getProperty(property("ghe-csp-unsafe-inline-scripts"), false),
                environment.getProperty(property("ghe-csp-unsafe-inline-styles"), true));
    }

    GheCspConfiguration(boolean enabled, boolean reportOnly, boolean unsafeEval,
            boolean inlineScripts, boolean inlineStyles)
            throws GuacamoleException {
        if (!enabled) {
            policy = null;
            return;
        }

        if (!reportOnly)
            throw new GuacamoleServerException("GHE CSP enforcement is not available in this increment. "
                    + "Set ghe-csp-report-only to true or disable GHE CSP.");

        policy = "script-src 'self'"
                + (unsafeEval ? " 'unsafe-eval'" : "")
                + (inlineScripts ? " 'unsafe-inline'" : "")
                + "; style-src 'self'"
                + (inlineStyles ? " 'unsafe-inline'" : "");
    }

    String getPolicy() {
        return policy;
    }

}
