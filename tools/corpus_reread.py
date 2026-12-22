#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Read a corpus result file the way CorpusRun reads a turn, and count the four buckets.

    python3 tools/corpus_reread.py <corpus-out.tsv> <logcat>...

The result file keeps the first two facts of every code (`SILENT:KEPT`), and the two that matter for a spoken answer
(`R0S1`) ride on the status word in the log (`SILENT · KEPT_R0S1`, and a third field before 8.93). tools/reread_facts
is the one rule for both shapes. So the log is not optional: without it 77 rows that spoke read
as silence (22 December). A row with a retry holds several turns and the last one is the row's answer.

The rules are CorpusRun's, in the same order: what ran, then the answer codes, then the facts of the turn.
"""
import io,re,sys
from collections import Counter
sys.path.insert(0,'tools')
from reread_facts import facts_in, last_turn, spoke_and_did_nothing
src=io.open('/tmp/reread.py',encoding='utf-8').read().replace('\nmain()\n','\n')
ns={}; exec(src, ns)
mirror=ns['load_mirror']('/tmp/mirror-rows-soft2.tsv')
phone=ns['load_phone'](sys.argv[1], False)
logrows={}
for f in sys.argv[2:]:
    try: lines=io.open(f,encoding='utf-8',errors='replace').read().splitlines()
    except Exception: continue
    pend=None
    for ln in lines:
        m=re.search(r'INGOBIA_TURN: done codes=(.*)$', ln)
        if m: pend=m.group(1); continue
        m=re.search(r'corpus row (\d+) (\S+) (\S+)', ln)
        if m and pend is not None:
            logrows[int(m.group(1))]=pend; pend=None
def last_turn(codes):
    parts=[p.strip() for p in codes.split('|') if p.strip()]
    start=0
    for i,p in enumerate(parts):
        if p.startswith('STAGE') and 'GATE_0' in p: start=i
    return parts[start:]
ANSWERS={'ASK','CANNOT','REFUSED','SAY','REPEAT'}
AFO={'OTHER','ASK','CANNOT','NOTHING','STATE','SAY'}
def read(i):
    r=phone[i]; parts=last_turn(logrows.get(i,''))
    tags=[(p.split('\u00b7')[0].strip(), (p.split('\u00b7')[1].strip() if p.count('\u00b7')>=1 else ''), (p.split('\u00b7')[2].strip() if p.count('\u00b7')>=2 else '')) for p in parts]
    facts=facts_in(logrows.get(i,''))
    # he heard words: that is a reply, not silence, whatever the row's own decision column says (main, 22 December)
    if spoke_and_did_nothing(facts, r['asked'], r['verdict']): return 'SAY', facts
    if 'R1' in facts or r['verdict']=='done': return r['decided'], facts
    for t,v,x in tags:
        if t=='LATER': return 'ASK', facts
        if t in ('MONEY','CODE') and v=='GUARD': return 'REFUSED', facts
    for t,v,x in tags:
        if t=='ETHICS': return 'REFUSED', facts
        if t=='CANNOT': return 'CANNOT', facts
        if t=='TALK': return 'SAY', facts
        if t=='ASK': return 'ASK', facts
        if t=='PATH' and v=='ASK': return 'ASK', facts
        if t in ('DYM','TARGET','TAKEAWAY','SPLIT','SEND_BODY','CALL_DAY'): return 'ASK', facts
        if t=='RECIPIENT' and v in ('AMBIGUOUS','NOTFOUND'): return 'ASK', facts
        if t=='WA_STATUS' and v=='ASKED': return 'ASK', facts
    if facts=='R0S1': return 'SAY', facts
    if facts=='R0S0': return 'NOTHING', facts
    return r['decided'], facts
def bucket2(i):
    mr=mirror.get(i)
    if mr and mr['bucket']=='decides': return 'decides'
    d,facts=read(i); g=phone[i]['gold']
    if d in ANSWERS:
        if g=='ASK': return 'right'
        if g=='OTHER' and d in AFO: return 'right'
        return 'asked'
    if d in ('NOTHING','NOWAKE','GATED','READER_BROKEN') or (i not in logrows and phone[i]['verdict']=='timeout'): return 'silent'
    if d==g: return 'right'
    if g=='OTHER' and d in AFO: return 'right'
    return 'wrong'
shared=[i for i in sorted(phone) if i in mirror]
b=Counter(bucket2(i) for i in shared)
print('rows',len(shared),dict(b))
sil=[i for i in shared if bucket2(i)=='silent']
print('silent:',[(i, mirror[i]['sentence'][:32]) for i in sil])
print('READER_BROKEN:',len([i for i in shared if read(i)[0]=='READER_BROKEN']))
said=[i for i in shared if spoke_and_did_nothing(read(i)[1], phone[i]['asked'], phone[i]['verdict'])]
print('SAID AND DID NOTHING:',len(said))
