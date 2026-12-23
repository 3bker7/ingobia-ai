#!/usr/bin/env python3
"""The recorder's three conditions, checked in the source before anything is published.

Main's conditions of 23 December:
  1. the door is open only while recording, and the status path in the same service is untouched;
  2. failure is closed - an unreadable screen records nothing;
  3. a step cap exists and stops.

A condition in a comment is not a condition. This reads the code.
"""
import sys

SERVICE = 'src/ai/ingobia/voice/WhatsAppStatusService.java'
GATE = 'src/ai/ingobia/voice/RecordGate.java'


def main():
    bad = []
    try:
        service = open(SERVICE, encoding='utf-8').read()
    except Exception as e:
        print('recorder gate: cannot read %s: %s' % (SERVICE, e))
        return 1
    try:
        gate = open(GATE, encoding='utf-8').read()
    except Exception as e:
        print('recorder gate: cannot read %s: %s' % (GATE, e))
        return 1

    # 1. guarded by the recording flag, and the early return happens only on a line the door produced
    if 'if (RecordGate.recording())' not in service:
        bad.append('%s: the recorder block is not guarded by RecordGate.recording()' % SERVICE)
    if 'String line = RecordGate.observe(' not in service:
        bad.append('%s: the accessibility event does not go through RecordGate.observe' % SERVICE)
    if 'if (line.length() > 0)' not in service:
        bad.append('%s: the recorder block does not return only on a line' % SERVICE)
    # the status path is still there and still runs: the money block that was at the top of the event
    if 'CaptureService.setMoneyFront(' not in service:
        bad.append('%s: the status path in the same service is gone' % SERVICE)
    # the recorder block must come before the money block, or the status path would be delayed by it
    rec = service.find('RecordGate.recording()')
    money = service.find('CaptureService.setMoneyFront(')
    if rec < 0 or money < 0 or rec > money:
        bad.append('%s: the recorder block is not before the status block' % SERVICE)

    # 2. failure closed
    if 'if (screenLabels == null || screenLabels.isEmpty()) return RecordSay.UNREADABLE;' not in gate:
        bad.append('%s: an unreadable screen is not closed off' % GATE)

    # 3. the cap
    if 'MAX_STEPS' not in gate or 'RecordSay.cap()' not in gate:
        bad.append('%s: no step cap, or no sentence at the cap' % GATE)

    for b in bad:
        print('  ' + b)
    if bad:
        print('RECORDER GATE: FAIL')
        return 1
    print('RECORDER GATE: PASS - open only while recording, the status path untouched, failure closed, a cap')
    return 0


if __name__ == '__main__':
    sys.exit(main())
