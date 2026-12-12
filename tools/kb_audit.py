#!/usr/bin/env python3
"""Audit the knowledge base: every entry must carry its evidence, or it is deleted.

Build-time check, never shipped. Runs over two JSONL files:
  entries.jsonl    one knowledge entry per line
  decisions.jsonl  one decision per line, with the entry ids it used, considered and rejected

Exit codes: 0 clean, 1 hard failure (a build should stop), 2 usage error.

Hard failures:
  - an entry with an empty evidence list
  - an evidence record missing source, observed_at, app_version, signature or what
  - an entry whose only evidence is a model, but whose state is not NOTE
  - a decision with outcome=act and no used ids
  - a decision naming an entry id that does not exist
  - an evidence record dated in the future

Soft actions (reported, not fatal):
  - an entry unreferenced for longer than --retire-days and below KNOWLEDGE is retired
  - an entry whose evidence app_version is behind the current version is flagged stale

With --fix, retired and orphaned entries are removed from the base and a tombstone line is written
to --tombstones, so a retired route is not silently re-learned with its old confidence.
"""

import argparse
import json
import sys
from datetime import date, datetime, timedelta

HARD = []
SOFT = []
RETIRED = []


def load(path):
    rows = []
    with open(path, encoding='utf-8') as f:
        for n, line in enumerate(f, 1):
            line = line.strip()
            if not line:
                continue
            try:
                rows.append(json.loads(line))
            except json.JSONDecodeError as e:
                HARD.append(f'{path}:{n} not valid JSON: {e}')
    return rows


def parse_date(value):
    if not value:
        return None
    for fmt in ('%Y-%m-%d', '%Y-%m-%dT%H:%M:%S', '%Y-%m-%dT%H:%M:%SZ'):
        try:
            return datetime.strptime(str(value)[:19], fmt).date()
        except ValueError:
            continue
    try:
        return datetime.fromisoformat(str(value).replace('Z', '+00:00')).date()
    except Exception:
        return None


def check_evidence(entry):
    eid = entry.get('id') or entry.get('key') or '<no id>'
    evidence = entry.get('evidence') or []
    if not isinstance(evidence, list) or not evidence:
        HARD.append(f'entry {eid}: no evidence record')
        return
    for i, rec in enumerate(evidence):
        for field in ('source', 'observed_at', 'app_version', 'signature', 'what'):
            if not rec.get(field):
                HARD.append(f'entry {eid}: evidence[{i}] missing {field}')
        src = (rec.get('source') or '').lower()
        if src not in ('vendor', 'recording', 'run', 'model'):
            HARD.append(f'entry {eid}: evidence[{i}] has unknown source {rec.get("source")!r}')
        when = parse_date(rec.get('observed_at'))
        if when and when > date.today():
            HARD.append(f'entry {eid}: evidence[{i}] dated in the future ({rec.get("observed_at")})')
    sources = {(r.get('source') or '').lower() for r in evidence if isinstance(r, dict)}
    if sources == {'model'} and entry.get('state') != 'note':
        HARD.append(f'entry {eid}: model-only evidence but state is {entry.get("state")!r}, must be "note"')


def check_references(entries, decisions, retire_days, now, current_versions):
    # Only a decision that USED an entry keeps it alive. Being considered or rejected is not use:
    # an entry that is always considered and never used is dead knowledge that still costs bytes.
    referenced = {}
    for d in decisions:
        for eid in (d.get('used') or []):
            referenced[eid] = max(referenced.get(eid, date.min), parse_date(d.get('ts')) or date.min)

    for entry in entries:
        eid = entry.get('id') or entry.get('key')
        last = referenced.get(eid)
        conf = float(entry.get('confidence') or 0)
        if entry.get('state') != 'knowledge' and (last is None or (now - last).days > retire_days):
            RETIRED.append((eid, 'unreferenced' if last else 'never referenced'))
            continue
        pkg = (entry.get('payload') or {}).get('package')
        ev = entry.get('evidence') or []
        if pkg and current_versions.get(pkg):
            if all(r.get('app_version') not in (None, current_versions[pkg]) for r in ev if isinstance(r, dict)):
                SOFT.append(f'entry {eid}: evidence is from a different version of {pkg} '
                            f'(current {current_versions[pkg]})')
        if conf >= 0.70 and entry.get('state') != 'knowledge':
            SOFT.append(f'entry {eid}: confidence {conf} but state {entry.get("state")!r}')


def check_decisions(decisions, entry_ids):
    for d in decisions:
        did = d.get('id') or '<no id>'
        used = d.get('used') or []
        if d.get('outcome') == 'act' and not used:
            HARD.append(f'decision {did}: outcome=act with no evidence ids')
        for eid in used + (d.get('considered') or []):
            if eid not in entry_ids:
                HARD.append(f'decision {did}: names entry {eid} that does not exist')
        for r in d.get('rejected') or []:
            if not isinstance(r, dict) or not r.get('reason'):
                HARD.append(f'decision {did}: rejection without a reason code')
            elif r.get('id') and r['id'] not in entry_ids:
                HARD.append(f'decision {did}: rejects entry {r["id"]} that does not exist')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--base', required=True, help='entries JSONL')
    ap.add_argument('--log', required=True, help='decisions JSONL')
    ap.add_argument('--retire-days', type=int, default=90)
    ap.add_argument('--now', default=None, help='YYYY-MM-DD, defaults to today')
    ap.add_argument('--versions', default=None, help='JSON file {package: installed version}')
    ap.add_argument('--fix', action='store_true', help='rewrite the base without retired entries')
    ap.add_argument('--tombstones', default='tombstones.jsonl')
    args = ap.parse_args()

    now = parse_date(args.now) or date.today()
    entries = load(args.base)
    decisions = load(args.log)
    current_versions = {}
    if args.versions:
        with open(args.versions, encoding='utf-8') as f:
            current_versions = json.load(f)

    entry_ids = {(e.get('id') or e.get('key')) for e in entries}

    for entry in entries:
        check_evidence(entry)
    check_decisions(decisions, entry_ids)
    check_references(entries, decisions, args.retire_days, now, current_versions)

    for line in HARD:
        print('FAIL ' + line)
    for line in SOFT:
        print('WARN ' + line)
    for eid, why in RETIRED:
        print(f'RETIRE {eid}: {why}')

    if args.fix and RETIRED:
        gone = {eid for eid, _ in RETIRED}
        kept = [e for e in entries if (e.get('id') or e.get('key')) not in gone]
        with open(args.base, 'w', encoding='utf-8') as f:
            for e in kept:
                f.write(json.dumps(e, ensure_ascii=False) + '\n')
        with open(args.tombstones, 'a', encoding='utf-8') as f:
            for eid, why in RETIRED:
                f.write(json.dumps({'id': eid, 'reason': why, 'retired_at': now.isoformat()},
                                   ensure_ascii=False) + '\n')
        print(f'FIXED removed {len(gone)} entries, tombstones appended to {args.tombstones}')

    print(f'\nentries={len(entries)} decisions={len(decisions)} hard={len(HARD)} '
          f'warn={len(SOFT)} retired={len(RETIRED)}')
    return 1 if HARD else 0


if __name__ == '__main__':
    sys.exit(main())
