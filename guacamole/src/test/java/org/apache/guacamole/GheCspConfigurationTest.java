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

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import org.apache.guacamole.environment.Environment;
import org.apache.guacamole.properties.GuacamoleProperty;
import org.junit.Assert;
import org.junit.Test;

public class GheCspConfigurationTest {

    @Test
    public void disabledHasNoPolicy() throws GuacamoleException {
        for (boolean reportOnly : new boolean[] {false, true})
            Assert.assertNull(new GheCspConfiguration(false, reportOnly,
                    false, false, true).getPolicy());
    }

    @Test(expected = GuacamoleException.class)
    public void unsupportedEnforcementRejected() throws GuacamoleException {
        new GheCspConfiguration(true, false, false, false, true);
    }

    @Test
    public void strictObservationPolicy() throws GuacamoleException {
        Assert.assertEquals("script-src 'self'; style-src 'self'",
                new GheCspConfiguration(true, true, false, false, false).getPolicy());
    }

    @Test
    public void allFlagCombinations() throws GuacamoleException {
        for (boolean eval : new boolean[] {false, true})
            for (boolean script : new boolean[] {false, true})
                for (boolean style : new boolean[] {false, true}) {
                    String[] directives = new GheCspConfiguration(true, true,
                            eval, script, style).getPolicy().split("; ");
                    Assert.assertEquals(2, directives.length);
                    Assert.assertEquals(eval, directives[0].contains("'unsafe-eval'"));
                    Assert.assertEquals(script, directives[0].contains("'unsafe-inline'"));
                    Assert.assertEquals(style, directives[1].contains("'unsafe-inline'"));
                }
    }

    /**
     * Exercise the real property parser using a minimal in-memory environment.
     */
    private static Environment environment(Map<String, String> values) {
        return (Environment) Proxy.newProxyInstance(Environment.class.getClassLoader(),
                new Class<?>[] { Environment.class }, (proxy, method, args) -> {
                    if (!"getProperty".equals(method.getName()) || args.length != 2)
                        throw new UnsupportedOperationException(method.getName());
                    GuacamoleProperty<?> property = (GuacamoleProperty<?>) args[0];
                    Object parsed = property.parseValue(values.get(property.getName()));
                    return parsed == null ? args[1] : parsed;
                });
    }

    @Test
    public void disabledIgnoresInactiveProperties() throws GuacamoleException {
        Map<String, String> values = new HashMap<>();
        values.put("ghe-csp-unsafe-eval", "invalid");
        Assert.assertNull(GheCspConfiguration.load(environment(values)).getPolicy());
    }

    @Test(expected = GuacamoleException.class)
    public void enabledRejectsInvalidProperties() throws GuacamoleException {
        Map<String, String> values = new HashMap<>();
        values.put("ghe-csp-enabled", "true");
        values.put("ghe-csp-report-only", "true");
        values.put("ghe-csp-unsafe-eval", "invalid");
        GheCspConfiguration.load(environment(values));
    }

    @Test(expected = GuacamoleException.class)
    public void invalidModuleSwitchRejected() throws GuacamoleException {
        Map<String, String> values = new HashMap<>();
        values.put("ghe-csp-enabled", "invalid");
        GheCspConfiguration.load(environment(values));
    }

    @Test
    public void repeatedConfigurationLoad() throws GuacamoleException {
        long iterations = Long.parseLong(System.getProperty(
                "ghe.validation.iterations", "2400"));
        Assert.assertTrue(iterations > 0);
        Map<String, String> values = new HashMap<>();
        Environment env = environment(values);
        String[] keys = {"ghe-csp-enabled", "ghe-csp-report-only",
            "ghe-csp-unsafe-eval", "ghe-csp-unsafe-inline-scripts",
            "ghe-csp-unsafe-inline-styles"};
        int[] valid = new int[24];
        int count = 0;
        String[] expected = new String[32];
        for (int flags = 0; flags < 32; flags++) {
            if ((flags & 3) == 1)
                continue;
            valid[count++] = flags;
            expected[flags] = (flags & 1) == 0 ? null
                    : "script-src 'self'" + ((flags & 4) != 0 ? " 'unsafe-eval'" : "")
                    + ((flags & 8) != 0 ? " 'unsafe-inline'" : "")
                    + "; style-src 'self'" + ((flags & 16) != 0 ? " 'unsafe-inline'" : "");
        }
        Assert.assertEquals(24, count);
        for (long i = 0; i < iterations; i++) {
            int flags = valid[(int) (i % count)];
            for (int bit = 0; bit < keys.length; bit++)
                values.put(keys[bit], (flags & (1 << bit)) != 0 ? "true" : "false");
            Assert.assertEquals(expected[flags], GheCspConfiguration.load(env).getPolicy());
        }
    }

}
