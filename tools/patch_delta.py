import sys, hashlib, struct

def read(p):
    with open(p,'rb') as f: return f.read()

BLK = 2048          # rolling window
STEP = 1

def index_of(data):
    idx = {}
    for i in range(0, len(data)-BLK+1, 256):   # sample every 256 bytes: cheap and enough
        idx.setdefault(data[i:i+BLK], i)
    return idx

def make_delta(old, new):
    idx = index_of(old)
    ops = []          # ('c', off, ln) or ('l', bytes)
    i = 0; lit = bytearray()
    n = len(new)
    while i < n:
        if i + BLK <= n:
            pos = idx.get(new[i:i+BLK])
            if pos is not None:
                # extend the match forward
                ln = BLK
                while i+ln < n and pos+ln < len(old) and new[i+ln] == old[pos+ln]:
                    ln += 1
                if lit:
                    ops.append(('l', bytes(lit))); lit = bytearray()
                # merge with previous copy when contiguous
                if ops and ops[-1][0]=='c' and ops[-1][1]+ops[-1][2]==pos:
                    ops[-1]=('c', ops[-1][1], ops[-1][2]+ln)
                else:
                    ops.append(('c', pos, ln))
                i += ln
                continue
        lit.append(new[i]); i += 1
    if lit: ops.append(('l', bytes(lit)))
    return ops

def varint(n):
    out = bytearray()
    while True:
        b = n & 0x7f; n >>= 7
        if n: out.append(b|0x80)
        else: out.append(b); break
    return bytes(out)

def encode(ops):
    out = bytearray(b'INGP1')
    out += varint(len(ops))
    for op in ops:
        if op[0]=='c':
            out += b'\x01' + varint(op[1]) + varint(op[2])
        else:
            out += b'\x00' + varint(len(op[1])) + op[1]
    return bytes(out)

def apply_delta(old, blob):
    assert blob[:5]==b'INGP1'
    def rd(b, i):
        s=0; sh=0
        while True:
            x=b[i]; i+=1; s |= (x&0x7f)<<sh; sh+=7
            if not x&0x80: return s, i
    i=5
    cnt, i = rd(blob, i)
    out=bytearray()
    for _ in range(cnt):
        t=blob[i]; i+=1
        if t==1:
            off,i = rd(blob,i); ln,i = rd(blob,i)
            out += old[off:off+ln]
        else:
            ln,i = rd(blob,i)
            out += blob[i:i+ln]; i+=ln
    return bytes(out)

if __name__ == '__main__':
    old = read(sys.argv[1]); new = read(sys.argv[2])
    ops = make_delta(old, new)
    blob = encode(ops)
    open(sys.argv[3],'wb').write(blob)
    back = apply_delta(old, blob)
    print("old", len(old), "new", len(new), "delta", len(blob),
          "ratio %.2f%%" % (100.0*len(blob)/len(new)),
          "identical", hashlib.sha256(back).hexdigest()==hashlib.sha256(new).hexdigest(),
          "ops", len(ops))

