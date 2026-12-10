/* SPDX-License-Identifier: Apache-2.0 */
'use strict';

// Experimental evaluator for the default Angular Translate MessageFormat
// configuration. No application bootstrap integration in this increment.
const parse = require('messageformat-parser').parse;
const MessageFormat = require('messageformat');
const own = (object, key) => Object.prototype.hasOwnProperty.call(object, key);

function compileStatic(locale, source) {
    if (typeof locale !== 'string' || typeof source !== 'string')
        throw new TypeError('Expected locale and message strings');
    const mf = new MessageFormat(locale);
    if (!own(mf.pluralFuncs, locale))
        throw new Error('Unsupported MessageFormat locale');
    const plural = mf.pluralFuncs[locale];
    const tokens = parse(source, plural);

    function argument(name, data) {
        return own(data, name) ? data[name] : undefined;
    }

    function sequence(items, context) {
        const parts = items.map(token => compileToken(token, context));
        return data => {
            if (!parts.length) return '';
            let result = parts[0](data);
            for (let i = 1; i < parts.length; i++)
                result = result + parts[i](data);
            return result;
        };
    }

    function compileToken(token, context) {
        if (typeof token === 'string') return () => token;
        if (token.type === 'argument')
            return data => argument(token.arg, data);
        if (token.type === 'octothorpe') {
            if (!context) return () => '#';
            return data => mf.runtime.number(argument(context.arg, data),
                context.arg, context.offset || 0);
        }
        if (token.type !== 'select' && token.type !== 'plural'
                && token.type !== 'selectordinal')
            throw new Error('Unsupported MessageFormat token: ' + token.type);

        const ordinal = token.type === 'selectordinal';
        const select = token.type === 'select';
        const offset = ordinal || select ? 0 : (token.offset || 0);
        if (!token.cases.some(entry => entry.key === 'other'))
            throw new Error('Missing other case');
        const branches = token.cases.map(entry => [entry.key,
            sequence(entry.tokens, select ? context : token)]);
        return data => {
            // Legacy MessageFormat evaluates all case expressions eagerly.
            // Retain that behavior for this compatibility experiment.
            const value = argument(token.arg, data);
            const cases = Object.create(null);
            for (const [key, render] of branches) cases[key] = render(data);
            return select ? mf.runtime.select(value, cases)
                : mf.runtime.plural(value, offset, plural, cases, ordinal ? 1 : undefined);
        };
    }

    return sequence(tokens, null);
}

module.exports = compileStatic;
