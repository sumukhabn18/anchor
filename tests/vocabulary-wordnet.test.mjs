import assert from 'node:assert/strict';
import {mkdtempSync, readFileSync, writeFileSync, unlinkSync, rmdirSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {DatabaseSync} from 'node:sqlite';
import {test} from 'node:test';
import {gunzipSync} from 'node:zlib';

test('bundled dictionary contains common and academic English meanings and preserves uncertain misses', () => {
    const directory = mkdtempSync(join(tmpdir(),'anchor-wordnet-test-'));
    const file = join(directory,'words.db');
    const asset = new URL('../app/src/main/assets/vocabulary/wordnet-3.0-v1.db.gz', import.meta.url);
    writeFileSync(file, gunzipSync(readFileSync(asset)));
    const db = new DatabaseSync(file, {readOnly:true});
    try {
        assert.equal(db.prepare('PRAGMA integrity_check').get().integrity_check,'ok');
        assert.equal(db.prepare('SELECT count(*) AS count FROM words').get().count,68488);
        assert.match(db.prepare('SELECT license FROM attribution').get().license,/Copyright 2006 by Princeton University/);
        const lookup = db.prepare('SELECT meaning FROM words WHERE term=?');
        const cases = {
            misogyny:/women/, serendipity:/fortunate/, epistemology:/knowledge/, heuristic:/rule/,
            parsimonious:/spend/, ubiquitous:/everywhere/, dissonance:/conflict/, stoichiometry:/reaction/,
            empirical:/experiment/, photosynthesis:/energy/, juxtaposition:/side by side/, extrapolate:/general/,
            hegemony:/dominance/, gregarious:/group/, syntax:/grammatical/, enthalpy:/internal energy/,
            isomer:/atoms/, dendrite:/neuron/, axiomatic:/proof/, erudite:/knowledge/,
            pragmatic:/practical/, penumbra:/shadow/
        };
        for (const [term, expected] of Object.entries(cases)) assert.match(lookup.get(term)?.meaning || '', expected, term);
        for (const absent of ['aquistic','rizz','spit bowling','aura farming']) assert.equal(lookup.get(absent),undefined);
    } finally {
        db.close();
        unlinkSync(file);
        rmdirSync(directory);
    }
});
