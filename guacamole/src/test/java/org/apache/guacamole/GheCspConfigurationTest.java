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
}
