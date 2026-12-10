/* SPDX-License-Identifier: Apache-2.0 */
'use strict';
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const parse = require('messageformat-parser').parse;
const MessageFormat = require('messageformat');
const compileStatic = require('./messageformat-static.cjs');
const mode = process.argv[2];
const fixtureFile = process.argv[3];
const count = Number(process.argv[4] || 50000000);
assert(Number.isSafeInteger(count) && count > 0);

function outcome(fn, data) {
    try {
        const value = fn(data);
        if (value === undefined) return ['undefined'];
        if (typeof value === 'number' && !Number.isFinite(value))
            return ['number', String(value)];
        return [typeof value, value];
    }
    catch (error) { return ['error', error.name]; }
}
function flatten(value, key, visit) {
    if (typeof value === 'string') visit(key, value);
    else if (value && typeof value === 'object')
        for (const k of Object.keys(value).sort()) flatten(value[k], key + '.' + k, visit);
}
function files(dir) {
    return fs.readdirSync(dir).sort().flatMap(name => {
        const p = path.join(dir, name);
        return fs.statSync(p).isDirectory() ? files(p) : p.endsWith('.json') ? [p] : [];
    });
}
function inputs(ast) {
    const keys = new Map();
    function walk(items) {
        for (const t of items) {
            if (typeof t === 'string') continue;
            if (t.arg !== undefined && !keys.has(t.arg)) keys.set(t.arg, new Set());
            if (t.cases) for (const c of t.cases) {
                keys.get(t.arg).add(c.key);
                walk(c.tokens);
            }
        }
    }
    walk(ast);
    if (!keys.size) return [{}];
    const values = [0, 1, 2, 3, 5, 11, 21, 101, 1.5, -1, '1', '2', 'sample', '', null];
    const result = values.map(value => Object.fromEntries([...keys.keys()].map(k => [k, value])));
    result.push({});
    for (const [key, cases] of keys) for (const value of cases)
        result.push(Object.fromEntries([...keys.keys()].map(k => [k, k === key ? value : 2])));
    return result;
}
if (mode === 'generate') {
    const messages = [], rejected = [];
    for (const root of process.argv.slice(5)) for (const file of files(root)) {
        const locale = path.basename(file, '.json');
        const mf = new MessageFormat(locale);
        flatten(JSON.parse(fs.readFileSync(file, 'utf8')), '', (key, source) => {
            let original, ast;
            try {
                ast = parse(source, mf.pluralFuncs[locale]);
                original = mf.compile(source);
            }
            catch (error) {
                rejected.push({file, key, locale, source, error: error.name, message: error.message});
                return;
            }
            messages.push({file, key, locale, source, samples: inputs(ast).map(data =>
                ({data, expected: outcome(original, data)}))});
        });
    }
    fs.writeFileSync(fixtureFile, JSON.stringify({messages, rejected}));
    console.log(JSON.stringify({mode, messages: messages.length, rejected: rejected.length,
        samples: messages.reduce((sum, m) => sum + m.samples.length, 0),
        sha256: crypto.createHash('sha256').update(fs.readFileSync(fixtureFile)).digest('hex')}));
}
else if (mode === 'verify') {
    const fixture = JSON.parse(fs.readFileSync(fixtureFile));
    const cases = [], dynamic = [];
    for (const m of fixture.messages) {
        const render = compileStatic(m.locale, m.source);
        for (const s of m.samples) {
            assert.deepEqual(outcome(render, s.data), s.expected, m.file + m.key);
            const entry = {render, data: s.data, expected: JSON.stringify(s.expected)};
            cases.push(entry);
            if (m.samples.length > 1) dynamic.push(entry);
        }
    }
    for (const m of fixture.rejected)
        assert.throws(() => compileStatic(m.locale, m.source), m.file + m.key);
    assert(dynamic.length > 0);
    let dynamicCalls = 0;
    const start = process.hrtime.bigint();
    for (let i = 0; i < count; i++) {
        const pool = i % 2 ? dynamic : cases;
        const test = pool[Math.floor(i / 2) % pool.length];
        assert.equal(JSON.stringify(outcome(test.render, test.data)), test.expected);
        if (i % 2) dynamicCalls++;
    }
    console.log(JSON.stringify({mode, iterations: count, dynamicCalls,
        messages: fixture.messages.length, rejected: fixture.rejected.length,
        cases: cases.length, parameterizedCases: dynamic.length, discrepancies: 0,
        seconds: Number(process.hrtime.bigint() - start) / 1e9,
        node: process.version, codeGenerationDisabled: process.execArgv.includes('--disallow-code-generation-from-strings')}));
}
else throw new Error('Expected generate or verify');
