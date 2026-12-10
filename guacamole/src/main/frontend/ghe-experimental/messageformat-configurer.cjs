/* SPDX-License-Identifier: Apache-2.0 */
'use strict';

const compileStatic = require('./messageformat-static.cjs');

// Adapter hook for the default MessageFormat configuration. Keep Angular
// Translate responsible for sanitization, locale selection and caching.
function configureMessageFormat(instance) {
    const locales = Object.keys(instance.pluralFuncs);
    if (locales.length !== 1)
        throw new Error('GHE requires a single MessageFormat locale');
    const locale = locales[0];

    instance.compile = function(source) {
        if (instance.bidiSupport || instance.intlSupport || instance.strictNumberSign
                || instance.noPluralKeyChecks || Object.keys(instance.fmt).length)
            throw new Error('GHE does not yet support customized MessageFormat options');
        return compileStatic(locale, source);
    };
}

module.exports = configureMessageFormat;
