# -*- coding: utf-8 -*-
"""Final training + the three questions the owner asked, measured: how much can be erased (pruning),
whether merging a specialist with a general model helps or averages the damage, and what the operating
point costs in size and accuracy. Every stage checkpoints so it can run inside one bash call at a time."""
import os, sys, json, time
import numpy as np
sys.path.insert(0, os.path.expanduser('~/work'))
import ingobia_model as M

DATA = os.path.expanduser('~/work/data')
OUT = os.path.expanduser('~/work/out_model')
os.makedirs(OUT, exist_ok=True)
CMD = [l for l in M.LABELS if l != 'OTHER']
CI = {l: i for i, l in enumerate(CMD)}
EPOCHS = int(os.environ.get('EPOCHS', '3'))
BATCH = 4000
STAGE = os.environ.get('STAGE', 'joint')

def load_all():
    X, Y, _ = M.load_tsv(os.path.join(DATA, 'train.tsv'))
    # app_taught.tsv is the sentences the app itself teaches (IntentModel.SEED and COVERAGE). It used to be skipped
    # silently when missing, and it was missing: every training run learned from the generator alone and came out
    # worse on exactly the sentences the app already teaches. A missing source is now a stop, not a shrug.
    taught = os.path.join(DATA, 'app_taught.tsv')
    if not os.path.exists(taught):
        raise SystemExit('missing %s: run python3 tools/app_taught.py first (it reads the app\'s own tables)' % taught)
    for f, rep in (('app_taught.tsv', 200), ('other_real.tsv', 1)):
        p = os.path.join(DATA, f)
        if os.path.exists(p):
            Xa, Ya, _ = M.load_tsv(p)
            if f == 'app_taught.tsv' and len(Xa) == 0:
                raise SystemExit('%s has no readable rows' % p)
            for _ in range(rep):
                X = X + Xa; Y = np.concatenate([Y, Ya])
    return X, Y

def train(X, Y, K, lr=0.15, epochs=None):
    m = M.Model(K=K, lr=lr)
    rng = np.random.RandomState(7)
    order = np.arange(len(X))
    for ep in range(epochs or EPOCHS):
        rng.shuffle(order)
        tl = 0.0
        for b in range(0, len(order), BATCH):
            tl += m.train_batch(X, Y, order[b:b + BATCH])
        print(f'   epoch {ep+1} loss {tl/ (len(order)//BATCH + 1):.4f}', flush=True)
    return m

def eval_sets(m, label_order):
    """Returns accuracy on each eval set, using this model's own label order."""
    out = {}
    for name in ['dev', 'test_clean', 'test_one', 'test_two', 'test_mix', 'app_assets']:
        p = os.path.join(DATA, name + '.tsv') if name != 'app_assets' else os.path.expanduser('~/work/app_assets.tsv')
        X, Y, S = M.load_tsv(p)
        pred, _ = m.predict(X)
        keep = np.array([M.LABELS[y] in label_order for y in Y])
        idx = np.nonzero(keep)[0]
        gold = np.array([label_order.index(M.LABELS[Y[i]]) for i in idx])
        p2 = pred[idx]
        out[name] = (int((p2 == gold).sum()), int(len(idx)), [S[i] for i in idx], gold, p2)
    return out

if STAGE == 'joint':
    X, Y = load_all()
    print(f'joint: {len(X)} lines, {len(M.LABELS)} classes', flush=True)
    m = train(X, Y, len(M.LABELS))
    np.savez_compressed(os.path.join(OUT, 'W_joint.npz'), W=m.W)
    for k, (ok, n, S, g, p) in eval_sets(m, M.LABELS).items():
        print(f'   {k:12s} {ok}/{n} ({100*ok/n:.2f}%)', flush=True)

elif STAGE == 'specialists':
    X, Y = load_all()
    keep = np.array([M.LABELS[y] != 'OTHER' for y in Y])
    Xc = [X[i] for i in np.nonzero(keep)[0]]
    Yc = np.array([CI[M.LABELS[Y[i]]] for i in np.nonzero(keep)[0]])
    print(f'command specialist: {len(Xc)} lines, {len(CMD)} classes', flush=True)
    a = train(Xc, Yc, len(CMD))
    np.savez_compressed(os.path.join(OUT, 'W_cmd.npz'), W=a.W)
    Yb = np.array([0 if M.LABELS[y] != 'OTHER' else 1 for y in Y])
    print(f'gate specialist (command vs not): {len(X)} lines, 2 classes', flush=True)
    b = train(X, Yb, 2)
    np.savez_compressed(os.path.join(OUT, 'W_gate.npz'), W=b.W)

elif STAGE == 'merge':
    Wj = np.load(os.path.join(OUT, 'W_joint.npz'))['W']
    Wa = np.load(os.path.join(OUT, 'W_cmd.npz'))['W']
    Wb = np.load(os.path.join(OUT, 'W_gate.npz'))['W']
    # (a) row-wise merge: the command rows from the specialist, the not-a-command row from the gate model
    Wr = np.zeros_like(Wj); Wr[:len(CMD)] = Wa; Wr[M.LI['OTHER']] = Wb[1]
    # (b) naive average of the two full models (what "merging" usually means)
    Wavg = 0.5 * (Wj + np.vstack([Wa, np.zeros((1, M.D), np.float32)]))
    res = {}
    for name, W in (('joint', Wj), ('row_merge', Wr), ('avg_merge', Wavg)):
        m = M.Model(); m.W = W.astype(np.float32)
        res[name] = {}
        for k, (ok, n, S, g, p) in eval_sets(m, M.LABELS).items():
            res[name][k] = round(100.0 * ok / n, 2)
            print(f'   {name:10s} {k:12s} {ok}/{n} ({100*ok/n:.2f}%)', flush=True)
    json.dump(res, open(os.path.join(OUT, 'merge.json'), 'w'), indent=1)

elif STAGE == 'export':
    # the file the phone loads is read with IngobiaModel.LABELS, in that order: sixteen classes (the fourteen
    # families plus ASK and CANNOT). A file with fourteen would have the last two positions renamed, so the export
    # refuses rather than write a file the app would misread.
    import re as _re
    src = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..',
                            'src/ai/ingobia/voice/IngobiaModel.java'), encoding='utf-8').read()
    m = _re.search(r'LABELS\s*=\s*\{(.*?)\};', src, _re.S)
    app_labels = _re.findall(r'"([A-Z_]+)"', m.group(1))
    if app_labels[:len(M.LABELS)] != list(M.LABELS):
        raise SystemExit('refusing to export: the training list (%s) is not the app\'s order (%s); a file in a '
                         'different order renames the classes' % (','.join(M.LABELS), ','.join(app_labels)))
    pad = len(app_labels) - len(M.LABELS)   # ASK and CANNOT: the app has them, this training does not
    if pad < 0:
        raise SystemExit('refusing to export: the training list has more classes (%d) than the app reads (%d)'
                         % (len(M.LABELS), len(app_labels)))
    W = np.load(os.path.join(OUT, 'W_joint.npz'))['W']
    m = M.Model(); m.W = W.astype(np.float32)
    curve = []
    for tau in [0.0, 3e-4, 1e-3, 3e-3, 0.01, 0.03, 0.05]:
        rows, size = M.export_sparse(m, tau)
        keep = m.W.copy(); m.W = M.apply_sparse(m, rows)
        accs = {}
        for k, (ok, n, S, g, p) in eval_sets(m, M.LABELS).items():
            accs[k] = round(100.0 * ok / n, 2)
        m.W = keep
        nz = int(sum(r[0].size for r in rows))
        print(f'   tau={tau:<6g} {size/1024:9.1f} KB nz={nz:8d} ' + ' '.join(f'{k}={v}' for k, v in accs.items()), flush=True)
        curve.append({'tau': tau, 'bytes': size, 'nonzero': nz, 'acc': accs})
    rows, size = M.export_sparse(m, 0.01)
    for _ in range(pad):
        # an empty block: the phone still finds the class at the right position, and the model never predicts it.
        # Measured 17 December: a 16-class training (ASK and CANNOT taught) costs app_assets 74.19% -> 52.72%, so
        # the two classes stay with the rules that already answer them until that cost is worth paying.
        rows.append((np.zeros(0, np.int32), np.zeros(0, np.int8), 1.0))
    with open(os.path.join(OUT, 'model.bin'), 'wb') as f:
        f.write(b'INGB' + bytes([18, len(app_labels), 48, 0]))   # the count the app reads, not the trained count
        for idx, q, scale in rows:
            f.write(np.float32(scale).tobytes()); f.write(np.int32(idx.size).tobytes())
            f.write(idx.astype(np.int32).tobytes()); f.write(q.astype(np.int8).tobytes())
    print(f'   model.bin {os.path.getsize(os.path.join(OUT,"model.bin"))/1024:.1f} KB', flush=True)
    json.dump({'curve': curve, 'labels': M.LABELS}, open(os.path.join(OUT, 'export.json'), 'w'), indent=1)
