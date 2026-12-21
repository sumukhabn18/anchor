"""Create a small, publisher-signable patch from single Kaikki entries, the current slang glossary or edited records."""
import argparse
import gzip
import importlib.util
import json
import re
import sqlite3
import subprocess
import tempfile
import urllib.parse
import urllib.request
import zipfile
from pathlib import Path

spec=importlib.util.spec_from_file_location('anchor_dictionary',Path(__file__).with_name('build-offline-dictionary.py'))
lex=importlib.util.module_from_spec(spec)
spec.loader.exec_module(lex)
MAX=4*1024*1024

def fetch(url,maximum):
    req=urllib.request.Request(url,headers={'User-Agent':'AnchorVocabularyDictionaryBuilder/1.0'})
    with urllib.request.urlopen(req,timeout=35) as response:
        data=response.read(maximum+1)
    if len(data)>maximum:raise ValueError('Upstream data exceeds the small-update limit')
    return data

def article(word):
    segments=[word[0],word[:2],word+'.jsonl']
    return 'https://kaikki.org/dictionary/English/meaning/'+'/'.join(urllib.parse.quote(v,safe='') for v in segments)

def pack(args):
    if args.start<1 or args.end<=args.start:raise ValueError('Choose increasing dictionary revisions')
    original=sqlite3.connect(args.database.resolve().as_uri()+'?mode=ro',uri=True)
    history={}
    revision=1
    for path in args.previous:
        with zipfile.ZipFile(path) as jar:
            lines=jar.read('dictionary.jsonl').decode().splitlines()
        header=json.loads(lines[0])
        if header['series']!='anchor-english-1' or header['from']!=revision:raise ValueError('Previous packs must form a continuous revision history')
        history.update((r['word'],r['senses']) for r in map(json.loads,lines[1:]))
        revision=header['to']
    if revision!=args.start:raise ValueError('Supply the previous packs for this revision')
    def before(word):
        if word in history:return history[word]
        r=original.execute('SELECT senses FROM words WHERE key=? AND word=?',(lex.norm(word),word)).fetchone()
        return json.loads(r[0]) if r else []
    changes={}
    def merge(word,source,fresh):
        if not fresh:return
        old=changes.get(word,before(word))
        old_source=[s for s in old if s[4]==source]
        if [s[:5] for s in old_source]==[s[:5] for s in fresh]:return
        if old_source:
            pos=old.index(old_source[0])
        else:pos=len(old)
        combined=[s for s in old if s[4]!=source]
        combined[pos:pos]=fresh
        changes[word]=combined[:8]
    with tempfile.TemporaryDirectory() as tmp:
        folder=Path(tmp)
        for word in args.word:
            if not lex.admissible(word):raise ValueError('Invalid headword')
            contents=fetch(article(word),2*1024*1024)
            path=folder/'word.gz'
            path.write_bytes(gzip.compress(contents))
            with sqlite3.connect(':memory:') as db:
                db.executescript('CREATE TABLE sense(word,score,src,pos,gloss,example,labels,page);CREATE TABLE alias(spelling,target,priority,pos);')
                lex.add_wikt(db,path)
                fresh=[];seen=set()
                for s in db.execute('SELECT pos,gloss,example,labels,src,page FROM sense WHERE word=? ORDER BY score,gloss',(word,)):
                    if s[1] not in seen:fresh.append(list(s));seen.add(s[1])
                merge(word,'wk',fresh[:6])
        if args.glossary:
            content=fetch('https://en.wikipedia.org/wiki/Glossary_of_2020s_slang',3*1024*1024)
            snapshot=re.search(rb'"wgRevisionId"\s*:\s*(\d+)',content)
            if not snapshot:raise ValueError('Cannot determine glossary revision')
            page=folder/'glossary.html';page.write_bytes(content)
            for word,_,src,pos,gloss,example,labels,anchor in lex.glossary_records(page):
                url='https://en.wikipedia.org/w/index.php?oldid='+snapshot[1].decode()+'#'+urllib.parse.quote(anchor)
                merge(word,'wp',[[pos,gloss,example,labels,src,url]])
    if args.records:
        for line in args.records.read_text(encoding='utf-8').splitlines():
            row=json.loads(line);word=row['word'];senses=row['senses']
            if not lex.admissible(word) or not 1<=len(senses)<=8:raise ValueError('Invalid entry')
            for s in senses:
                if len(s)!=6 or any(not isinstance(x,str) or len(x)>1200 for x in s) or s[4] not in ('ed','wp','wn','wk') or not s[1].strip():raise ValueError('Invalid source or sense')
            changes[word]=senses
    changes={w:v for w,v in changes.items() if v!=before(w)}
    if not changes:
        original.close()
        print('Dictionary is current for the selected sources. No update file was created.')
        return
    header={'series':'anchor-english-1','from':args.start,'to':args.end}
    lines=[header]+[{'word':w,'senses':changes[w]} for w in sorted(changes)]
    data=('\n'.join(json.dumps(row,ensure_ascii=False,separators=(',',':')) for row in lines)+'\n').encode()
    if len(data)>MAX or len(changes)>5000:raise ValueError('Split this update into smaller packs')
    with zipfile.ZipFile(args.out,'w',zipfile.ZIP_DEFLATED) as jar:jar.writestr('dictionary.jsonl',data)
    if args.keystore:
        subprocess.run(['jarsigner','-keystore',str(args.keystore),str(args.out),args.alias],check=True)
    print(f'{len(changes)} changed headwords, {args.out.stat().st_size} bytes, revision {args.end}')
    original.close()

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--database',type=Path,default=lex.ASSETS/'english.db')
    p.add_argument('--word',action='append',default=[])
    p.add_argument('--glossary',action='store_true')
    p.add_argument('--records',type=Path,help='Optional reviewed replacement rows in the dictionary.jsonl format, without a header')
    p.add_argument('--previous',action='append',type=Path,default=[])
    p.add_argument('--from-revision',dest='start',type=int,required=True)
    p.add_argument('--to-revision',dest='end',type=int,required=True)
    p.add_argument('--out',type=Path,required=True)
    p.add_argument('--keystore',type=Path,help='Use the existing app release key and enter its password at the local jarsigner prompt')
    p.add_argument('--alias',default='anchor-release')
    pack(p.parse_args())
