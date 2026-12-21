# Anchor offline vocabulary

Open **Notes**, choose a vocabulary notebook, type a word or phrase and press Enter. Anchor saves it immediately. Paste multiple lines and choose **Import** to save up to 1,000 entries in one transaction. Reopen a notebook to resume its queue. Notebook storage has no daily cap. Search all notebooks from Notes or search the open notebook from its header. Long-press an entry to correct it. Long-press the notebook title to export a PDF.

## Lookup order

1. Saved definitions across notebooks, with manual corrections first and separate keys for different usage sentences.
2. The installed offline English database and any publisher-signed dictionary updates. The earlier small Anchor word list remains a fallback. Indexed matches support punctuation, spacing, apostrophe and hyphen variants, verb forms and possessive idioms.
3. Permanently cached successful lookups on this device.
4. The free English Dictionary API. Only the headword is sent. For a supplied sentence, Anchor accepts a unique sense or a sense supported by the sentence. It stores the source page and supported license returned by the service.
5. The configured Firebase-authenticated vocabulary service for an unresolved individual request. A bulk import runs the dictionary queue. Paid escalation requires an individual Retry.

The UI shows a short meaning, a source, and an example or usage note when available. The index stores up to six senses per headword. Where a common article, pronoun, preposition or auxiliary verb shares a spelling with a letter, unit or regionalism, the ordinary grammatical sense comes first. A supplied usage sentence can help select a sense. Explicitly unresolved spellings can request context. Successful retries update the existing row and preserve manual edits.

## Data and reuse

The shipped SQLite file contains 643,013 headword spellings, 637,282 distinct normalized headwords, 163,294 multiword entries, 919,948 retained senses, 502,125 alias records and 79,646 sense records with examples. Source counts overlap at the headword level. WordNet and Wiktionary coverage includes phrasal verbs and less frequent vocabulary. Of the alias records, 497,889 lead to a retained sense with a compatible part of speech. The remainder can continue to the free or AI lookup path. Filtering excludes many proper names, alternative scripts and inflections with ambiguous targets. The index does not represent the entire unfiltered dump.

| Collection | Retained senses | Terms with a sense from this collection | Reuse |
| --- | ---: | ---: | --- |
| Princeton WordNet 3.0 | 148,910 | 108,588 | Princeton's WordNet 3.0 license |
| English Wiktionary via Kaikki.org | 770,899 | 611,078 | CC BY-SA 4.0 |
| Wikipedia contributors’ Glossary of 2020s slang | 137 | 137 | CC BY-SA 4.0 |
| Anchor’s two additional expression glosses | 2 | 2 | CC BY-SA 4.0 |

The maintained slang source is Wikipedia’s **Glossary of 2020s slang**. The base uses revision 1389970809. The two additional editorial entries explain documented uses of *stop the cap* and *let him cook*. The other requested expressions use the imported Wiktionary material, including a possessive alias for *not my circus, not my monkeys*. [Glossary revision](https://en.wikipedia.org/w/index.php?oldid=1389970809) · [Wiktionary phrase entry](https://en.wiktionary.org/wiki/not_someone%27s_circus,_not_someone%27s_monkeys)

The unencrypted database, source metadata, attribution and license texts ship in `assets/vocabulary`. Open **Dictionary credits and updates** from the existing notebook-title menu to read attribution. Source lines link to the page used for Wikimedia definitions. The PDF includes source and applicable license information. The selection and arrangement of the adapted lexical database are available under CC BY-SA 4.0. WordNet material retains its original license. [Princeton license](https://wordnet.princeton.edu/license-and-commercial-use) · [Kaikki English data](https://kaikki.org/dictionary/English/) · [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)

## Optional small dictionary updates

A publisher can refresh selected headwords or the maintained slang glossary on demand. These commands run on a desktop. They fetch individual Kaikki records and the glossary article. The phone receives only the resulting signed data pack. No extra service, background downloader or Android library is required.

```powershell
python scripts/build-dictionary-update.py --word rizz --word delulu --glossary --from-revision 1 --to-revision 2 --out anchor-dictionary.jar --keystore "$env:USERPROFILE\AnchorKeys\anchor-release.jks" --alias anchor-release
```

Enter the signing password in the local JDK prompt. If the sources have no changes, the builder reports that the dictionary is current. A publisher can pass `--records reviewed.jsonl` to supply reviewed additions or replacements. Each record contains `word` and `senses`. Each sense stores the part of speech, meaning, example, usage labels, source identifier and source page, in that order. The accepted source IDs are `wn`, `wk`, `wp` and `ed`. Editorial records require an HTTPS evidence URL. Preserve upstream attribution for source material. For later updates, pass the published packs in revision order using `--previous`.

On the phone, long-press the notebook title, choose **Dictionary credits and updates**, then **Open update file**. Anchor verifies the publisher signature and revision, checks the data and applies the patch in one transaction to a separate database. A repeated pack is safe. The uncompressed data limit is 4 MiB and the entry limit is 5,000 per pack. The base APK and user notebooks remain available throughout.

## Reproducing the base

The full upstream datasets are needed only to build a new base. The build tool uses Python 3.11 or newer, SQLite and Beautiful Soup 4 for the Wikipedia glossary. Supply a source cache outside the Android project.

```powershell
python scripts/build-offline-dictionary.py --cache C:\Data\AnchorDictionarySources
python scripts/test-offline-dictionary.py --json build-logs/offline-data-audit.json
```

The source manifest contains the download URLs, revisions, SHA-256 hashes and credits. Kaikki’s current URL changes with new extracts. A replay of this release requires the compressed October 2026 snapshot with the recorded hash. The importer fails if a downloaded source differs. It streams the large JSONL corpus, uses a temporary disk-backed SQLite staging database, excludes referenced third-party quotations, deduplicates senses and creates indexed alias targets. The device copies and verifies the bundled database on a lookup worker on first use and subsequently opens it read-only. [Source manifest](../scripts/dictionary-sources.json)

## AI safeguards and verification

The project remains `<your-firebase-project>`, service `anchor-vocabulary`, region `asia-south1`. The previous production configuration used 10 paid attempts per account per UTC day. The existing backend source supports the previously approved 100 per account and 600 shared per day. This offline update makes no cloud deployment or paid-limit change. The Android client remembers an exhausted daily allowance across restarts until the UTC reset. Database and free dictionary lookups continue. Credentials belong in Google Secret Manager.

For the actual signed update, use the old APK with `scripts/test-vocabulary-upgrade.py seed`, then use the new one with `verify`. The `phrases` stage runs the eleven required expressions and two uncertain inputs in airplane mode. The `recoverySeed` stage on the old APK and `recover` on the update verify a failed row by ID in airplane mode. The `grammar` stage checks twelve common grammatical words in the signed app. The `bulk` stage imports 600 fresh words, reopens the signed app and checks entry 601. The `ai` stage makes a separate live test for an expression absent from the offline database. Each stage takes `--serial <emulator-id>` and can share a `--state` file. The Android instrumentation includes dictionary timing, precedence, cross-notebook search, budget persistence and signed update-pack tests. [Release verification](../dist/VOCABULARY_VERIFICATION.md)
