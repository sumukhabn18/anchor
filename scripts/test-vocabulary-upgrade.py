"""Use a disposable, root-enabled Android emulator to test a signed Anchor update in place."""
import argparse
import base64
import hashlib
import json
import os
import re
import shlex
import sqlite3
import subprocess
import time
from pathlib import Path
from xml.etree import ElementTree


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("stage", choices=("seed", "verify", "ai", "bulk", "phrases", "grammar", "credits", "recoverySeed", "recover"))
    parser.add_argument("--serial", required=True)
    parser.add_argument("--apk", type=Path)
    parser.add_argument("--state", type=Path, default=Path("build/vocabulary-upgrade-state.json"))
    args = parser.parse_args()
    if not re.fullmatch(r"emulator-\d+", args.serial):
        parser.error("This fixture is for a disposable emulator")
    if args.stage in ("seed", "verify") and (not args.apk or not args.apk.is_file()):
        parser.error("Supply the signed APK for this upgrade step")
    sdk = Path(os.getenv("ANDROID_HOME") or Path(os.environ["LOCALAPPDATA"]) / "Android" / "Sdk")
    adb = [str(sdk / "platform-tools" / ("adb.exe" if os.name == "nt" else "adb")), "-s", args.serial]
    package = "com.anchor.focus"
    db = "/data/data/" + package + "/databases/anchor_vocabulary_v1.db"

    def run(*command, timeout=45):
        return subprocess.check_output(adb + list(command), encoding="utf-8", errors="replace", timeout=timeout).strip()

    def shell(*command):
        return run("shell", shlex.join(map(str, command)))

    def sql(query):
        data = shell("su", "0", "sqlite3", "-readonly", "-cmd", ".timeout 5000", "-json", db, query)
        return json.loads(data or "[]")

    def tree():
        shell("uiautomator", "dump", "/data/local/tmp/anchor-vocab-release-check.xml")
        return ElementTree.fromstring(shell("cat", "/data/local/tmp/anchor-vocab-release-check.xml"))

    def tap(label, hold=False):
        deadline = time.monotonic() + 10
        while time.monotonic() < deadline:
            nodes = list(tree().iter("node"))
            for n in nodes:
                if not any(label.casefold() == n.get(k, "").casefold() for k in ("text", "content-desc", "hint")):
                    continue
                x, y, right, bottom = map(int, re.findall(r"\d+", n.get("bounds")))
                cx, cy = (x+right)//2, (y+bottom)//2
                if hold:
                    shell("input","swipe",cx,cy,cx,cy,800)
                else:
                    shell("input","tap",cx,cy)
                return
            time.sleep(.15)
        raise AssertionError(f"Visible control missing: {label}")

    def enter(value):
        tap("Type a word, press Enter…")
        shell("input", "text", value.replace(" ", "%s"))
        shell("input", "keyevent", "KEYCODE_ENTER")

    def open_notes():
        shell("su", "0", "am", "start", "-W", "-n", package + "/.NotesActivity")

    def entries():
        return sql("SELECT id,notebook_id,term,meaning,source,status,created,example FROM definitions ORDER BY id")

    def digest(item):
        return hashlib.sha256(json.dumps(item, sort_keys=True).encode()).hexdigest()

    def note_digest():
        path = "/data/data/" + package + "/shared_prefs/anchor_notebook_v1.xml"
        return shell("su", "0", "sha256sum", path).split()[0]

    def result(book_id, term, exclude=(), previous_attempt=None):
        end = time.monotonic() + 38
        while time.monotonic() < end:
            matches = [e for e in entries() if e["notebook_id"] == book_id and e["term"] == term and e["id"] not in exclude]
            for row in matches:
                if row["status"] in ("pending", "pending_dictionary"):
                    continue
                if previous_attempt is not None and previous_attempt == attempt(row["id"]):
                    continue
                return row
            time.sleep(.14)
        raise AssertionError(f"Lookup did not finish for {term}")

    def attempt(row_id):
        if not re.fullmatch(r"[a-fA-F0-9-]+", row_id):
            raise ValueError("Invalid fixture row id")
        return sql("SELECT attempt FROM definitions WHERE id='"+row_id+"'")[0]["attempt"]

    if args.stage in ("seed", "verify"):
        if not shell("pm", "path", package).startswith("package:"):
            raise RuntimeError("An existing Anchor install is required")
        install = run("install", "-r", str(args.apk.resolve()), timeout=150)
        if "Success" not in install:
            raise RuntimeError(install)
        device_path = shell("pm", "path", package).removeprefix("package:")
        assert shell("sha256sum", device_path).split()[0] == hashlib.sha256(args.apk.read_bytes()).hexdigest()
        print("PASS In-place installation and installed APK hash", flush=True)
    if args.stage == "seed":
        marker = str(int(time.time()))
        title = "Upgrade " + marker
        open_notes()
        tap("+  Normal note")
        tap("Title")
        shell("input", "text", "UpgradeNote"+marker)
        tap("Start writing…")
        shell("input", "text", "Preserve%sthis%snormal%snote.")
        tap("‹ Notes")
        tap("✦  Vocabulary note")
        tap("e.g. English words, Engineering, Phrases")
        shell("input", "text", title.replace(" ", "%s"))
        tap("Create")
        deadline = time.monotonic()+8
        while True:
            books = sql("SELECT id,title FROM notebooks")
            book_id = next((row["id"] for row in books if row["title"] == title), None)
            if book_id:
                break
            if time.monotonic() > deadline:
                raise AssertionError("Notebook creation did not complete")
            time.sleep(.1)
        tap(title)
        enter("Prudent")
        assert result(book_id, "Prudent")["status"] == "verified"
        before = {r["id"] for r in entries() if r["notebook_id"] == book_id}
        enter("Stop the cap")
        old = result(book_id, "Stop the cap", before)
        data = {"title":title, "book":book_id, "previousPhrase":old["id"], "phraseStatus":old["status"],
                "normalNotes":note_digest(), "entries":{r["id"]:digest(r) for r in entries()},
                "books":{r["id"]:r["title"] for r in books}}
        args.state.parent.mkdir(parents=True, exist_ok=True)
        args.state.write_text(json.dumps(data), encoding="utf-8")
        print(f"PASS Captured {len(data['entries'])} entries, {len(books)} notebooks and normal notes. Previous phrase status {old['status']}")
        return

    data = json.loads(args.state.read_text(encoding="utf-8"))
    shell("am", "force-stop", package)
    open_notes()
    if args.stage == "bulk":
        title = "Offline import "+str(int(time.time()))
        tap("✦  Vocabulary note")
        tap("e.g. English words, Engineering, Phrases")
        shell("input", "text", title.replace(" ", "%s"))
        tap("Create")
        tap(title)
        book_id = next(r["id"] for r in sql("SELECT id,title FROM notebooks") if r["title"] == title)
        assert re.fullmatch(r"[a-fA-F0-9-]+", book_id)
        prior = {r["term"].casefold() for r in entries()}
        prior.update(r["headword"].casefold() for r in sql("SELECT headword FROM vocabulary_cache"))
        project = Path(__file__).resolve().parents[1]
        asset = project / "app/src/main/assets/vocabulary/english.db"
        with sqlite3.connect(asset.as_uri()+"?mode=ro", uri=True) as lexicon:
            candidates = lexicon.execute("SELECT word FROM words WHERE key=word AND length(word) BETWEEN 8 AND 14 AND word NOT GLOB '*[^a-z]*' ORDER BY key")
            terms = []
            for (term,) in candidates:
                if term not in prior:
                    terms.append(term)
                    if len(terms) == 600:
                        break
        assert len(terms) == 600
        fixture = base64.b64encode("\n".join(terms).encode()).decode()
        previous = shell("cmd", "connectivity", "airplane-mode")
        try:
            shell("cmd", "connectivity", "airplane-mode", "enable")
            time.sleep(2)
            start = time.monotonic()
            tested = run("shell", shlex.join(["am","instrument","-w","-e","stage","releaseBatchInput","-e","fixture",fixture,
                       "com.anchor.focus.studio18.test/com.anchor.focus.VocabularyDeviceChecks"]), timeout=45)
            if "PASS Confirmed 600" not in tested:
                raise AssertionError(tested)
            deadline = start+110
            while time.monotonic() < deadline:
                ready = sql("SELECT count(*) AS total FROM definitions WHERE status='verified' AND notebook_id='"+book_id+"'")[0]["total"]
                if ready == 600:
                    break
                time.sleep(.25)
            def batch_rows():
                return sql("SELECT term,meaning,source,status FROM definitions WHERE notebook_id='"+book_id+"' ORDER BY created,rowid")
            saved = batch_rows()
            assert [r["term"] for r in saved] == terms and all(r["status"] == "verified" and r["meaning"] and "offline dictionary" in r["source"] for r in saved), (len(saved), ready)
            print(f"PASS Signed release saved and defined 600 fresh words through the offline UI in {time.monotonic()-start:.2f}s", flush=True)
            shell("am", "force-stop", package)
            open_notes()
            tap(title)
            assert batch_rows() == saved
            enter(terms[421])
            limit = time.monotonic()+8
            while time.monotonic()<limit:
                after = batch_rows()
                if len(after)==601 and after[-1]["status"]=="verified":
                    break
                time.sleep(.15)
            assert after[:-1] == saved and after[-1] == saved[421]
            print("PASS Signed release retained all 600 after process death and reused its offline cache for entry 601",flush=True)
        finally:
            if previous == "disabled":
                shell("cmd", "connectivity", "airplane-mode", "disable")
        return
    tap(data["title"])
    if args.stage == "recoverySeed":
        assert shell("cmd","connectivity","airplane-mode")=="enabled"
        prior = {row["term"].casefold() for row in entries()}
        prior.update(row["headword"].casefold() for row in sql("SELECT headword FROM vocabulary_cache"))
        samples = {"touch grass":"outside", "ragebait":"anger", "bed rotting":"bed", "enshittification":"quality"}
        for term, clue in samples.items():
            if term in prior:
                continue
            before = {row["id"] for row in entries() if row["notebook_id"] == data["book"]}
            enter(term)
            failed = result(data["book"],term,before)
            if failed["status"] != "unknown":
                continue
            data["recovery"] = {"term":term, "id":failed["id"], "clue":clue}
            data["entries"] = {row["id"]:digest(row) for row in entries()}
            args.state.write_text(json.dumps(data),encoding="utf-8")
            print(f"PASS Previous signed release saved an unresolved {term!r} in airplane mode")
            return
        raise AssertionError("No previously untested failure fixture was available")
    if args.stage == "recover":
        assert shell("cmd","connectivity","airplane-mode")=="enabled"
        fixture=data["recovery"]
        term=fixture["term"]
        before={r["id"] for r in entries() if r["notebook_id"]==data["book"]}
        initial=attempt(fixture["id"])
        tap("⌕  Search")
        tap("Find words and meanings…")
        shell("input","text",term.replace(" ","%s"))
        tap("Retry definition for "+term)
        value=result(data["book"],term,before-{fixture["id"]},initial)
        after={r["id"] for r in entries() if r["notebook_id"]==data["book"]}
        assert before==after and value["id"]==fixture["id"] and value["status"]=="verified"
        assert "offline dictionary" in value["source"] and fixture["clue"] in value["meaning"].casefold()
        assert value["meaning"] in [n.get("text","") for n in tree().iter("node")]
        print(f"PASS Signed update retried {term!r} in airplane mode and displayed its offline meaning on the same saved row")
        return
    if args.stage == "credits":
        tap(data["title"],hold=True)
        tap("Dictionary credits and updates")
        labels=" ".join(n.get("text","") for n in tree().iter("node"))
        assert "Princeton University" in labels and "creativecommons.org/licenses/by-sa/4.0" in labels
        tap("Open update file")
        deadline=time.monotonic()+8
        while time.monotonic()<deadline:
            focus=shell("dumpsys","window")
            if any("documentsui" in l.lower() for l in focus.splitlines() if "mCurrentFocus=" in l):
                break
            time.sleep(.2)
        else: raise AssertionError("The system dictionary file picker did not open")
        shell("input","keyevent","KEYCODE_BACK")
        print("PASS Signed app displayed the source licenses and opened Android's dictionary update file picker")
        return
    if args.stage == "verify":
        current = {r["id"]:digest(r) for r in entries()}
        assert all(current.get(i) == h for i, h in data["entries"].items())
        titles = {r["id"]:r["title"] for r in sql("SELECT id,title FROM notebooks")}
        assert all(titles.get(i) == t for i,t in data["books"].items())
        assert note_digest() == data["normalNotes"]
        enter("Obstreperous")
        value = result(data["book"], "Obstreperous")
        assert value["status"] == "verified" and "WordNet" in value["source"] and re.search(r"defiant|boisterous|tumultuous", value["meaning"], re.I)
        print(f"PASS {len(data['entries'])} original entries, {len(data['books'])} notebooks, and normal notes survived the signed update")
        print(f"PASS New release dictionary result: {value['term']} | {value['source']} | {value['meaning']}")
        return

    cases = {"Stop the cap":r"lyi|lies|dishonest|exaggerat|truth","Piece of cake":r"easy|simple|little effort",
             "Not my circus, not my monkeys":r"responsib|problem|concern|involv","Aquistic":None}
    if args.stage=="grammar":
        if shell("cmd","connectivity","airplane-mode")!="enabled":
            raise RuntimeError("The grammar check requires airplane mode")
        cases={"I":"speaker","a":"indefinite","an":"vowel","the":"definite","we":"speaker",
               "and":"together","it":"refer","at":"place","to":"towards","is":"of be","are":"of be","were":"of be"}
    elif args.stage=="phrases":
        if shell("cmd","connectivity","airplane-mode")!="enabled":
            raise RuntimeError("The offline phrase check requires airplane mode")
        cases.update({"No cap":r"truth|genuine","In the nick of time":r"last|moment","Bite the bullet":r"accept|difficult",
                      "Break a leg":r"luck","Let him cook":r"time|interrupt","Rizz":r"charm|attract",
                      "Delulu":r"delus","Aura farming":r"cool|impress|charism","Spit bowling":None})
    else:
        cases={"main-character energy in a changelog":r"attention|drama|focus|prominen|importance|emphasis|self"}
    failures = 0
    for term, expected in cases.items():
        before = {r["id"] for r in entries() if r["notebook_id"] == data["book"]}
        start = time.monotonic()
        if term == "Stop the cap" and any(r["id"] == data["previousPhrase"] and r["status"] == "unknown" for r in entries()):
            initial_attempt = attempt(data["previousPhrase"])
            tap("⌕  Search")
            tap("Find words and meanings…")
            shell("input", "text", "Stop%sthe%scap")
            tap("Retry definition for Stop the cap")
            value = result(data["book"], term, before - {data["previousPhrase"]}, initial_attempt)
            assert value["id"] == data["previousPhrase"] and len(before) == len([r for r in entries() if r["notebook_id"] == data["book"]])
        else:
            enter(term)
            value = result(data["book"], term, before)
        shown = [n.get("text", "") for n in tree().iter("node")]
        visible = value["meaning"] in shown
        if expected:
            passed = visible and value["status"] == "verified" and ("offline dictionary" if args.stage in ("phrases","grammar") else "Anchor AI") in value["source"] and re.search(expected, value["meaning"], re.I)
        else:
            passed = visible and value["status"] == "needs_context" and "Add context" in shown
        print(f"{'PASS' if passed else 'FAIL'} {term} | {time.monotonic()-start:.2f}s | {value['source'] or value['status']} | {value['meaning']} | visible={visible}", flush=True)
        if not passed:
            failures += 1
        if "Close search" in shown:
            tap("Close search")
    if failures:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
