"""Audit the shipped SQLite directly. Count actual rows and time indexed lookups on this machine."""
import argparse
import collections
import hashlib
import json
import re
import sqlite3
import statistics
import time
import unicodedata
from pathlib import Path

DB=Path(__file__).resolve().parents[1]/'app/src/main/assets/vocabulary/english.db'
def norm(t):
    t=unicodedata.normalize('NFKC',t).lower().replace('’',"'")
    return re.sub(r'[,;:!?…“”"‐‑–—\s-]+',' ',t).strip(' .')
def resolve(db,term):
    key=norm(term)
    row=db.execute('SELECT word,senses FROM words WHERE key=? ORDER BY (word=?) DESC,(word=lower(word)) DESC LIMIT 1',(key,term)).fetchone()
    if row:return row[0],json.loads(row[1]),False
    alias=db.execute('SELECT target,pos FROM aliases WHERE key=? ORDER BY (alias=?) DESC LIMIT 1',(key,term)).fetchone()
    if alias:
        w,pos=alias
        row=db.execute('SELECT senses FROM words WHERE key=? AND word=?',(norm(w),w)).fetchone()
        assert row, (term,w)
        senses=json.loads(row[0])
        return w,[s for s in senses if not pos or s[0]==pos],True
    return None

def audit(path):
    db=sqlite3.connect(path.resolve().as_uri()+'?mode=ro',uri=True)
    db.execute('PRAGMA cache_size=-8192')
    assert db.execute('PRAGMA integrity_check').fetchone()[0]=='ok'
    count=collections.Counter()
    contributors=collections.Counter()
    source_words=collections.Counter()
    expressions=collections.Counter()
    for word,blob in db.execute('SELECT word,senses FROM words'):
        senses=json.loads(blob)
        assert 1<=len(senses)<=6
        count['headwords']+=1
        count['multiword']+=int(' ' in word)
        seen=set()
        for pos,meaning,example,labels,source,credit in senses:
            assert pos and meaning and source in ('wn','wk','wp','ed')
            if source=='ed':assert credit.startswith('https://')
            contributors[source]+=1
            count['senses']+=1
            count['examples']+=bool(example)
            count['labelled_senses']+=bool(labels)
            seen.add(source)
        for src in seen:
            source_words[src]+=1
            expressions[src]+=(' ' in word)
    count['aliases']=db.execute('SELECT COUNT(*) FROM aliases').fetchone()[0]
    count['normalized_headwords']=db.execute('SELECT COUNT(DISTINCT key) FROM words').fetchone()[0]
    recorded=json.loads(db.execute("SELECT value FROM meta WHERE key='counts'").fetchone()[0])
    assert all(count[k]==recorded[k] for k in ['headwords','multiword','senses','aliases','normalized_headwords'])
    assert dict(contributors)==recorded['senses_by_source']
    words=['Piece of cake','Stop the cap','No cap','Not my circus, not my monkeys','In the nick of time','Bite the bullet','Break a leg','Let him cook','Rizz','Delulu','Aura farming','Aquistic','Spit bowling','spitballing','Misogyny','Miraculous','Pneumonoultramicroscopicsilicovolcanoconiosis','Serendipity','Obstreperous','Epistemology','Parsimonious','Intransigent','Equanimity','Ameliorate','Taciturn','Juxtaposition','I','a']
    grammatical = {'a':('article','indefinite'),'an':('article','vowel'),'the':('article','definite'),
                   'I':('pron','speaker'),'he':('pron','male'),'we':('pron','speaker'),
                   'it':('pron','refer'),'and':('conj','together'),'at':('prep','place'),
                   'to':('prep','towards'),'of':('prep','belonging'),'is':('verb',' of be'),
                   'are':('verb',' of be'),'were':('verb',' of be')}
    words.extend(term for term in grammatical if term not in words)
    answers={}
    for word in words:
        match=resolve(db,word)
        if word in ('Aquistic','Spit bowling'):
            assert match is None
            answers[word]={'result':'no exact entry or alias'}
        else:
            assert match and match[1],word
            if word in grammatical:
                pos, clue = grammatical[word]
                assert match[1][0][0] == pos and clue in match[1][0][1].lower(), (word,match[1][0])
            answers[word]={'canonical':match[0],'alias':match[2],'source':match[1][0][4],'meaning':match[1][0][1]}
    for table,k in [('words','key'),('aliases','key')]:
        plan=str(db.execute('EXPLAIN QUERY PLAN SELECT * FROM '+table+' WHERE '+k+'=?',('anything',)).fetchall())
        assert 'SEARCH' in plan and 'PRIMARY KEY' in plan
    sample=[r[0] for r in db.execute('SELECT word FROM words WHERE key=word LIMIT 2000 OFFSET 120000')]
    elapsed=[]
    for word in sample:
        tick=time.perf_counter_ns();assert resolve(db,word);elapsed.append((time.perf_counter_ns()-tick)/1000)
    props=dict(x.split('=',1) for x in path.with_name('english.properties').read_text().splitlines())
    with path.open('rb') as f:digest=hashlib.file_digest(f,'sha256').hexdigest()
    assert digest==props['sha256'] and path.stat().st_size==int(props['bytes'])
    return {'counts':count,'senses_by_source':contributors,'headwords_by_source':source_words,'multiword_by_source':expressions,'sqlite_bytes':path.stat().st_size,'sha256':digest,'desktop_median_us':round(statistics.median(elapsed),2),'desktop_p95_us':round(sorted(elapsed)[1899],2),'cases':answers}

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--db',type=Path,default=DB);p.add_argument('--json',type=Path)
    args=p.parse_args();result=audit(args.db)
    output=json.dumps(result,ensure_ascii=False,indent=2)
    if args.json:args.json.write_text(output+'\n',encoding='utf-8')
    print(output)
