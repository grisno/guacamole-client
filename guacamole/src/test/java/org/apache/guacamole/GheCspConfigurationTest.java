/* SPDX-License-Identifier: Apache-2.0 */
package org.apache.guacamole;

import org.junit.Test;

public class GheCspConfigurationTest {

    @Test
    public void configurationRegressions() throws GuacamoleException {
        GheCspPolicyChecks.regressions();
    }

    @Test
    public void deterministicPolicyRendering() throws GuacamoleException {
        GheCspPolicyChecks.repeat(Long.parseLong(System.getProperty(
                "ghe.validation.iterations", "2400")));
    }
}
