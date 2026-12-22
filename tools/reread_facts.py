#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""The turn's own facts, read the way CorpusRun reads them.

The app writes the guard's line in two shapes, and both mean the same thing:

    SILENT · KEPT · R0S1     the shape 8.88 wrote: the facts are a third field
    SILENT · KEPT_R0S1       the shape 8.93 writes: the facts are glued onto the status word, because the result
                             row keeps one value per code and R/S in a third field were dropped from the file

A reader that only looks at a third field sees no facts at all in the second shape, so a turn where the app spoke
and ran nothing falls through to the parser's own code and is written down as NOTHING. That is what happened to
five rows of the 900+ quarter on 8.93 (22 December) while their own log line said R0S1.

`CorpusRun.factsIn` is the same rule on the app's side; `test/CorpusRunTest` and the suite check in `test/run.sh`
keep the two in step.
"""
import re

FACT = re.compile(r'^R[01]S[01]$')


def tags(line):
    """The codes of one turn, split into (tag, value, third) the way CorpusRun's tag/value/extra do."""
    out = []
    for part in (line or '').split('|'):
        part = part.strip()
        if not part:
            continue
        bits = [b.strip() for b in part.split('\u00b7')]
        while len(bits) < 3:
            bits.append('')
        out.append((bits[0], bits[1], bits[2]))
    return out


def last_turn(line):
    """The codes of the last turn in a row that holds several (a retry re-runs the row, and the last turn is the answer)."""
    parts = [p.strip() for p in (line or '').split('|') if p.strip()]
    start = 0
    for i, p in enumerate(parts):
        if p.startswith('STAGE') and 'GATE_0' in p:
            start = i
    return '|'.join(parts[start:])


def facts_in(line):
    """The facts of the row's last turn (R0S1 and its three siblings), or "" when it wrote none.

    The slice is part of the rule, not of the caller: a row with a retry holds two turns and two facts lines, and
    reading the whole line takes the first turn's facts for the row's answer. Rows 540, 542 and 545 on 8.88 are
    that shape - the first attempt wrote R1S1 and the second wrote R0S1 - and reading the first one wrote them as
    silence when the row had spoken (22 December).
    """
    for tag, value, third in tags(last_turn(line)):
        if tag != 'SILENT':
            continue
        if FACT.match(third or ''):
            return third
        cut = (value or '').rfind('_')
        if cut >= 0:
            tail = value[cut + 1:].strip()
            if FACT.match(tail):
                return tail
    return ''


def spoke(facts):
    """True when the turn's own facts say he heard something: S1 is «said out loud»."""
    return 'S1' in (facts or '')


def spoke_and_did_nothing(facts, acted, verdict):
    """A reply that did not do the thing: he heard words, no action ran, and the row is not done.

    MAIN'S RULE, 22 December: silence means he heard not one word and nothing happened. Any words at all is a reply,
    even words that are useless or misunderstood - the quality of the reply is counted in the wrong column, not in
    the silence column. This is its own class and it is counted apart from a useful question.
    """
    return spoke(facts) and not acted and verdict != 'done'
