# The rule that broke: a build is advertised only after it passes the gate

Written 12 December 2026, after the updater was found advertising 5.44 (versionCode 76) while the external review
had returned DO NOT SHIP on it. The manifest was moved ahead of the release decision, so every installed copy was
offered a build that had failed its gate.

## The rule

1. **`version.json` and `version-nonative.json` move in the same commit as the release decision, and never ahead
   of it.** A build exists when it is built. It is advertised only when the gate says it may be.
2. **The advertised file is the file the manifest names.** `version.json.apk` points at `ingobia-ai.apk`, so the
   bytes at that path must be exactly the bytes whose `sha256` the manifest declares. A failed build is kept as
   `ingobia-ai-<version>.apk` if it is worth keeping, and it is never named by the manifest or listed in
   `previous`.
3. **`previous` is a list of versions that were good when they were published**, never a place to park a build
   that failed. The updater falls back through it, so a failed build in that list is still an offered build.
4. **The sha in the manifest is computed from the file that is being pointed at**, in the same step that publishes
   it, never copied from a note or from a previous run.
5. **A rollback is a release**: it changes the manifest, the files and the page in one commit, and it is verified
   live afterwards by fetching the manifest and hashing the served file.

## What this cost

From the moment 5.44 was advertised until it was rolled back, any installed copy that checked for an update could
have downloaded it. The updater verifies the signature and the hash before installing, so a corrupted download was
never the risk; the risk was that the build was genuinely there and genuinely bad.
