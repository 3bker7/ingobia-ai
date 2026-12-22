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


def facts_in(line):
    """The facts this turn wrote (R0S1 and its three siblings), or "" when it wrote none."""
    for tag, value, third in tags(line):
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
