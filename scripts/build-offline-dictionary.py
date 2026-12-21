"""Build the Android offline dictionary. Inputs are pinned by SHA-256 in dictionary-sources.json."""
import argparse
import collections
import gzip
import hashlib
import itertools
import json
import os
import re
import sqlite3
import tempfile
import unicodedata
import urllib.request
import zipfile
from contextlib import ExitStack, closing
from pathlib import Path
from bs4 import BeautifulSoup

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'app/src/main/assets/vocabulary'
SOURCES = Path(__file__).with_name('dictionary-sources.json')
POLICY = Path(__file__).with_name('vocabulary-editorial.json')
TRANS = str.maketrans({"’":"'", "‘":"'", "ʼ":"'", "‐":" ", "‑":" ", "–":" ", "—":" ", "-":" "})
LABELS = {'slang','Internet','Internet-slang','colloquial','informal','idiomatic','figuratively','proverb','vulgar','derogatory','offensive','humorous','ironic','sarcastic','archaic','obsolete','dated','rare','UK','US','Australia','Ireland','African-American-Vernacular-English','chiefly','euphemistic','phrasal-verb'}
POS = {'noun','verb','adj','adv','intj','phrase','proverb','prep','conj','pron','det','num','particle','article','contraction','postp','prep_phrase','adj_phrase','adv_phrase'}

# Closed-class English words frequently share a spelling with a unit, symbol or regionalism.
# Prefer their ordinary grammatical reading while retaining other indexed senses.
FUNCTION_POS = {
    word: pos
    for pos, words in {
        'article': 'a an the',
        'pron': 'I me you he him she her it we us they them myself yourself himself herself itself ourselves yourselves themselves',
        'det': 'my your his its our their this that these those',
        'conj': 'and or but if because although whereas while',
        'prep': 'at by for from in into of on onto to with without',
        'verb': 'am is are was were been being has had does did done',
    }.items() for word in words.split()
}

def grammatical_gloss(pos, glosses):
    if pos == 'article' and len(glosses) > 1:
        if glosses[1].endswith('...'):
            return glosses[1].removesuffix('...') + '.'
        return glosses[0].rstrip('.') + '. ' + glosses[-1]
    if pos in ('conj', 'pron', 'det') and len(glosses) > 1:
        return glosses[0]
    return glosses[-1]

def norm(value):
    s = unicodedata.normalize('NFKC',value).translate(TRANS).lower()
    return ' '.join(re.sub(r'[,;:!?…“”"]', ' ', s).split()).strip(' .')

def clean(value):
    return ' '.join(value.split()) if isinstance(value,str) else ''

def admissible(word):
    return ((1 < len(word) <= 90 or word in ('a','I')) and len(word.split()) <= 12 and any(c.isalpha() for c in word)
            and all(c in " .'’‐‑–—,-!?/0123456789" or c.isalpha() and 'LATIN' in unicodedata.name(c,'') for c in word))

def sha(path):
    with path.open('rb') as f: return hashlib.file_digest(f,'sha256').hexdigest()

def prepare(directory):
    config=json.loads(SOURCES.read_text('utf-8'))
    directory.mkdir(parents=True,exist_ok=True)
    for name,record in config.items():
        path=directory/record['file']
        if not path.exists():
            draft=path.with_suffix(path.suffix+'.download')
            req=urllib.request.Request(record['url'],headers={'User-Agent':'AnchorVocabularyDictionaryBuilder/1.0'})
            with urllib.request.urlopen(req,timeout=90) as response, draft.open('wb') as out:
                while chunk:=response.read(1024*1024):out.write(chunk)
            if sha(draft)!=record['sha256']:raise ValueError('Source differs from its pinned release: '+name)
            os.replace(draft,path)
        if sha(path)!=record['sha256']: raise ValueError('Source digest differs: '+name)
    return {k:directory/v['file'] for k,v in config.items()}

def add_wordnet(db,path):
    types={1:'noun',2:'verb',3:'adj',4:'adv',5:'adj'}
    with zipfile.ZipFile(path) as archive:
        rankings={}
        for line in archive.read('wordnet/index.sense').decode().splitlines():
            entry,offset,rank,count=line.split()
            lemma,code=entry.split('%')
            rankings[(types[int(code[0])],offset,lemma)]=(int(rank),int(count))
        for pos in ('noun','verb','adj','adv'):
            for row in archive.read('wordnet/data.'+pos).decode().splitlines():
                if not re.match(r'^\d{8} ',row):continue
                fields,desc=row.split(' | ',1)
                atoms=fields.split()
                gloss=re.split(r';\s*"',desc,maxsplit=1)[0].strip()
                examples=re.findall(r';\s*"([^"]+)"',desc)
                for token in atoms[4:4+2*int(atoms[3],16):2]:
                    lemma=re.sub(r'\((?:p|a|ip)\)$','',token)
                    word=lemma.replace('_',' ')
                    if not admissible(word) or (word!=word.lower() and not (word.isupper() and len(word)<=5)):continue
                    nr,count=rankings.get((pos,atoms[0],lemma.lower()),(5,0))
                    score=24+min(nr-1,10)*5-min(count,5)
                    example=next((v for v in examples if len(v)<=175 and word in v.lower()),'')
                    db.execute('INSERT INTO sense VALUES(?,?,?,?,?,?,?,?)',(word,score,'wn',pos,gloss,example,'',''))
            for line in archive.read('wordnet/'+pos+'.exc').decode().splitlines():
                forms=[s.replace('_',' ') for s in line.split()]
                if len(forms)>1 and admissible(forms[0]) and admissible(forms[1]):
                    db.execute('INSERT INTO alias VALUES(?,?,?,?)',(forms[0],forms[1],5,pos))
        return archive.read('wordnet/LICENSE')

def add_wikt(db,path):
    with gzip.open(path,'rb') as data:
        for raw in data:
            v=json.loads(raw)
            word=clean(v.get('word'))
            pos=v.get('pos')
            if v.get('lang_code')!='en' or pos not in POS or not admissible(word):continue
            preferred = FUNCTION_POS.get(word) == pos
            candidates = []
            for i,s in enumerate(v.get('senses',())):
                tags=set(s.get('tags',()))
                links=s.get('alt_of') or s.get('form_of')
                auxiliary_form = (preferred and pos == 'verb' and len(links or ()) == 1
                                  and links[0].get('word') in ('be','have','do') and not s.get('alt_of'))
                if links and not auxiliary_form:
                    target=clean(links[0].get('word'))
                    if len(links)==1 and target!=word and admissible(target) and not tags.intersection({'misspelling','nonstandard','proscribed','eye-dialect'}):
                        db.execute('INSERT INTO alias VALUES(?,?,?,?)',(word,target,2 if s.get('alt_of') else 4,pos))
                    continue
                if tags.intersection({'no-gloss','translation-hub','misspelling','alt-of'}) or ('form-of' in tags and not auxiliary_form):continue
                glosses=s.get('glosses',[])
                if not glosses:continue
                gloss=clean(grammatical_gloss(pos,glosses) if preferred else glosses[-1])
                if not (3<=len(gloss)<=420) or gloss in ('(This entry is here for translation purposes only.)','Used other than figuratively or idiomatically: see the constituent entries.'):continue
                if 'other than figuratively' in gloss.lower() or 'see the individual entries' in gloss.lower():continue
                # Quoted examples can belong to outside authors. Keep only unreferenced use examples.
                example=next((clean(e.get('text')) for e in s.get('examples',[]) if e.get('type')=='example' and not e.get('ref') and not e.get('url') and 4<=len(clean(e.get('text')))<=165),'')
                labels=', '.join(sorted(tags & LABELS))
                score=34+min(i,12)*3
                if ' ' in word and (pos in ('phrase','proverb','intj') or tags.intersection({'idiomatic','figuratively','slang','phrasal-verb'})):score-=24
                if tags.intersection({'archaic','obsolete','rare','dated'}):score+=42
                if preferred:
                    score -= 48
                    etymology = str(v.get('etymology_number') or 1)
                    if etymology.isdecimal():
                        score += 6 * min(3, max(0, int(etymology)-1))
                    if tags & {'nonstandard','dialectal','proscribed','regional','colloquial'}:
                        score += 36
                    if auxiliary_form:
                        score -= 24
                    if word == 'of' and glosses[0] == 'Expressing possession.':
                        score -= 48
                candidates.append((word,score,'wk',pos,gloss,example,labels,''))
                if not preferred and len(candidates)==8:break
            if preferred:
                candidates.sort(key=lambda row: row[1])
            db.executemany('INSERT INTO sense VALUES(?,?,?,?,?,?,?,?)',candidates[:8])

def glossary_records(path):
    soup=BeautifulSoup(path.read_bytes(),'html.parser')
    for dt in soup.select('dt:has(dfn)'):
        raw=clean(dt.dfn.get_text(' ',strip=True))
        first=dt.find_next_sibling()
        if first is None or first.name!='dd' or not first.select_one('sup.reference'):continue
        for tag in first.select('sup, style, .mw-editsection'):tag.decompose()
        description=re.sub(r'\s+([,.!?;:])',r'\1',clean(first.get_text(' ',strip=True)))
        word=re.sub(r'\s+\((?:noun|verb|adjective|adverb|phrase)\)$','',raw)
        # Slash-separated distinct terms and explanatory titles require individual editorial review.
        if not admissible(word) or '/' in word or not 6<=len(description)<=650:continue
        if len(description)>320:
            description=re.split(r'(?<=[.!?])\s+',description,maxsplit=1)[0]
        if len(description)<=320:yield (word,35,'wp','expression',description,'','internet slang',dt.get('id','') or raw)

def build(directory,dest):
    sources=prepare(directory)
    dest.mkdir(parents=True,exist_ok=True)
    policy=json.loads(POLICY.read_text(encoding='utf-8'))
    with tempfile.TemporaryDirectory(dir=directory) as scratch, ExitStack() as connections:
        stage=connections.enter_context(closing(sqlite3.connect(Path(scratch)/'staging.sqlite')))
        stage.executescript('PRAGMA journal_mode=OFF;PRAGMA synchronous=OFF;PRAGMA temp_store=FILE;PRAGMA cache_size=-49152;CREATE TABLE sense(word,score,src,pos,gloss,example,labels,page);CREATE TABLE alias(spelling,target,priority,pos);')
        print('Importing WordNet',flush=True)
        wn_license=add_wordnet(stage,sources['wordnet'])
        print('Importing Kaikki English',flush=True)
        add_wikt(stage,sources['wiktionary'])
        stage.executemany('INSERT INTO sense VALUES(?,?,?,?,?,?,?,?)',glossary_records(sources['slang']))
        for v in policy['senses']:
            stage.execute('INSERT INTO sense VALUES(?,?,?,?,?,?,?,?)',(v['word'],3,'ed',v['pos'],v['meaning'],v.get('example',''),v['label'],v['evidence']))
        stage.execute('CREATE INDEX stage_by_word ON sense(word,score,src,gloss)')
        stage.commit()
        print('Compacting senses and resolving aliases',flush=True)
        file=Path(scratch)/'english.db'
        db=connections.enter_context(closing(sqlite3.connect(file)))
        db.executescript('PRAGMA page_size=8192;PRAGMA journal_mode=OFF;PRAGMA synchronous=OFF;PRAGMA cache_size=-49152;CREATE TABLE words(key TEXT,word TEXT,senses TEXT NOT NULL,PRIMARY KEY(key,word)) WITHOUT ROWID;CREATE TABLE aliases(key TEXT,alias TEXT,target TEXT NOT NULL,pos TEXT NOT NULL,PRIMARY KEY(key,alias)) WITHOUT ROWID;CREATE TABLE meta(key TEXT PRIMARY KEY,value TEXT NOT NULL) WITHOUT ROWID;')
        totals=collections.Counter()
        for word,rows in itertools.groupby(stage.execute('SELECT word,src,pos,gloss,example,labels,page FROM sense ORDER BY word,score,src,gloss'),lambda x:x[0]):
            senses=[]
            seen=set()
            parts=set()
            ranked=list(rows)
            # Retain the top sense of each part of speech before adding further senses.
            ordered=[]
            for row in ranked:
                if row[2] not in parts:
                    parts.add(row[2])
                    ordered.append(row)
            ordered.extend(ranked)
            for _,src,pos,meaning,example,labels,page in ordered:
                identity=norm(meaning)
                if identity in seen:continue
                seen.add(identity)
                senses.append([pos,meaning,example,labels,src,page])
                totals[src]+=1
                if len(senses)==6:break
            db.execute('INSERT INTO words VALUES(?,?,?)',(norm(word),word,json.dumps(senses,ensure_ascii=False,separators=(',',':'))))
            # Wiktionary records many idioms with a possessive slot in the lemma.
            if "someone's" in word or "one's" in word:
                for pronoun in ("my","your","his","her","our","their"):
                    alias=re.sub(r"\b(?:someone|one)'s\b",pronoun,word)
                    if alias!=word:stage.execute('INSERT INTO alias VALUES(?,?,?,?)',(alias,word,1,''))
        db.execute('CREATE TEMP TABLE targets(word TEXT PRIMARY KEY) WITHOUT ROWID')
        db.execute('INSERT INTO targets SELECT word FROM words')
        for spelling,rows in itertools.groupby(stage.execute('SELECT spelling,target,pos FROM alias ORDER BY spelling,priority,target'),lambda x:x[0]):
            for _,target,pos in rows:
                if not db.execute('SELECT 1 FROM targets WHERE word=?',(target,)).fetchone():continue
                if norm(spelling)==norm(target) or db.execute('SELECT 1 FROM targets WHERE word=?',(spelling,)).fetchone():break
                db.execute('INSERT INTO aliases VALUES(?,?,?,?)',(norm(spelling),spelling,target,pos))
                break
        stats={'headwords':db.execute('SELECT COUNT(*) FROM words').fetchone()[0],
               'normalized_headwords':db.execute('SELECT COUNT(DISTINCT key) FROM words').fetchone()[0],
               'multiword':db.execute("SELECT COUNT(*) FROM words WHERE instr(word,' ')>0").fetchone()[0],
               'senses':sum(totals.values()),'senses_by_source':dict(totals),
               'aliases':db.execute('SELECT COUNT(*) FROM aliases').fetchone()[0]}
        for k,v in {'format':'1','series':'anchor-english-1','release':'1','counts':json.dumps(stats),'sources':SOURCES.read_text('utf-8'),'license_wordnet':wn_license.decode(),'license_wikimedia':sources['license'].read_text('utf-8')}.items():
            db.execute('INSERT INTO meta VALUES(?,?)',(k,v))
        db.commit()
        db.execute('VACUUM')
        assert db.execute('PRAGMA quick_check').fetchone()[0]=='ok'
        db.close()
        stage.close()
        (dest/'english.properties').write_text('sha256='+sha(file)+'\nbytes='+str(file.stat().st_size)+'\n',encoding='ascii')
        os.replace(file,dest/'english.db')
        (dest/'CC-BY-SA-4.0.txt').write_bytes(sources['license'].read_bytes())
        print(json.dumps(stats),flush=True)
        print('SQLite bytes', (dest/'english.db').stat().st_size,flush=True)

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--cache',type=Path,required=True)
    parser.add_argument('--out',type=Path,default=ASSETS)
    args=parser.parse_args()
    build(args.cache,args.out)
