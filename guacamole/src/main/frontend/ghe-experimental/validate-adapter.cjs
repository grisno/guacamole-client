/* SPDX-License-Identifier: Apache-2.0 */
'use strict';
const assert = require('node:assert/strict');
const fs = require('node:fs');
const crypto = require('node:crypto');
const configure = require('./messageformat-configurer.cjs');
const [mode, adapterPath, corpusPath, referencePath, rawCount] = process.argv.slice(2);
const count = Number(rawCount || 50000000);
assert(Number.isSafeInteger(count) && count > 0);
let Provider;
const moduleStub = {constant() {return this;}, provider(name, constructor) {Provider = constructor; return this;}};
global.angular = {module() {return moduleStub;}, isFunction(v) {return typeof v === 'function';}, isNumber(v) {return typeof v === 'number';}};
require(require('node:path').resolve(adapterPath));
function service(strict, locale, sanitize) {
    const provider = new Provider();
    if (strict) provider.messageFormatConfigurer(configure);
    const stores = new Map();
    const factory = key => {
        const entries = new Map();
        const cache = {get: k => entries.get(k), put: (k, v) => entries.set(k, v)};
        stores.set(key, cache); return cache;
    };
    factory.get = key => stores.get(key);
    const s = provider.$get[provider.$get.length - 1]({sanitize}, factory, 'test');
    s.setLocale(locale);
    return s;
}
function outcome(s, message, data) {
    try {
        const value = s.interpolate(message, {...data});
        if (value === undefined) return '["undefined"]';
        if (typeof value === 'number' && !Number.isFinite(value)) return JSON.stringify(['number', String(value)]);
        return JSON.stringify([typeof value, value]);
    } catch (e) {return JSON.stringify(['error', e.name]);}
}
const corpus = JSON.parse(fs.readFileSync(corpusPath));
const services = new Map();
const strict = mode === 'verify';
assert(strict || mode === 'generate');
if (strict) assert(process.execArgv.includes('--disallow-code-generation-from-strings'));
function adapter(locale) {
    if (!services.has(locale)) services.set(locale, service(strict, locale, v => v));
    return services.get(locale);
}
const cases = corpus.messages.flatMap(m => m.samples.map(sample => ({
    s: adapter(m.locale), message: m.source, data: sample.data, parameterized: m.samples.length > 1
})));
const run = c => outcome(c.s, c.message, c.data);
const cold = cases.map(run);
const warm = cases.map(run);
const rejected = corpus.rejected.map(m => outcome(adapter(m.locale), m.source, {}));
const reference = {cold, warm, rejected};
if (!strict) {
    fs.writeFileSync(referencePath, JSON.stringify(reference));
    console.log(JSON.stringify({mode, cases: cases.length, rejected: rejected.length, sha256: crypto.createHash('sha256').update(fs.readFileSync(referencePath)).digest('hex')}));
} else {
    assert.deepEqual(reference, JSON.parse(fs.readFileSync(referencePath)));
    const calls = [];
    const probe = service(true, 'en', (v, type, strategy) => {calls.push([type,strategy]); return v;});
    assert.equal(probe.interpolate('Hello {NAME}', {NAME:'example'}, undefined, 'escape'), 'Hello example');
    assert.deepEqual(calls, [['params','escape'],['text','escape']]);
    const dynamic = cases.map((c,i) => i).filter(i => cases[i].parameterized);
    assert(dynamic.length > 0);
    const start = process.hrtime.bigint();
    for (let i=0;i<count;i++) {
        const index = i % 2 ? dynamic[Math.floor(i/2) % dynamic.length] : Math.floor(i/2) % cases.length;
        const actual = run(cases[index]);
        if (actual !== warm[index]) throw new Error('Mismatch at iteration ' + i);
    }
    console.log(JSON.stringify({mode, iterations:count, cases:cases.length, parameterizedCases:dynamic.length,
        rejected:rejected.length, discrepancies:0, seconds:Number(process.hrtime.bigint()-start)/1e9,
        node:process.version, codeGenerationDisabled:true, sanitizer:'identity test double; separate call-order assertion'}));
}
