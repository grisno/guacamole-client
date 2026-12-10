/* SPDX-License-Identifier: Apache-2.0 */
'use strict';
const assert = require('node:assert/strict');
const MessageFormat = require('messageformat');
const config = require.resolve('../src/app/index/config/indexTranslationConfig.js');
for (const mode of [null, 'report-only', 'compatibility', 'strict']) {
    const calls = [];
    let configured;
    global.document = {documentElement:{getAttribute(name) {
        assert.equal(name,'data-ghe-csp-mode'); return mode;
    }}};
    const translate = Object.fromEntries(['fallbackLanguage','preferredLanguage','useSanitizeValueStrategy','useLoader','useMessageFormatInterpolation'].map(name=>[name,(...args)=>calls.push([name,...args])]));
    const providers = {'$translateProvider':translate, preferenceServiceProvider:{preferences:{language:'en'}}, '$translateMessageFormatInterpolationProvider':{messageFormatConfigurer(fn){configured=fn;}}};
    global.angular = {module(name){assert.equal(name,'index'); return {config(spec){spec[1]({get(name){assert(Object.hasOwn(providers,name)); return providers[name];}});}};}};
    delete require.cache[config];
    require(config);
    assert.deepEqual(calls,[['fallbackLanguage','en'],['preferredLanguage','en'],['useSanitizeValueStrategy','escape'],['useLoader','translationLoader'],['useMessageFormatInterpolation']]);
    if (mode === 'strict') {
        assert.equal(typeof configured,'function');
        const mf = new MessageFormat('en');
        configured(mf);
        assert.equal(mf.compile('Hello {NAME}')({NAME:'example'}),'Hello example');
        for (const option of ['bidiSupport','intlSupport','strictNumberSign','noPluralKeyChecks']) {
            mf[option]=true;
            assert.throws(()=>mf.compile('Hello'),/customized/);
            mf[option]=false;
        }
        mf.fmt.custom=()=>'';
        assert.throws(()=>mf.compile('Hello'),/customized/);
    } else assert.equal(configured,undefined);
}
console.log(JSON.stringify({modes:4,strictHookOnly:true,upstreamConfigurationPreserved:true,unsupportedOptionsRejected:5,codeGenerationDisabled:process.execArgv.includes('--disallow-code-generation-from-strings')}));
