import os, sys
PHOTOS = os.environ.get("PADVIEWER_PHOTOS", "photos")
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import json, numpy as np
O = json.load(open('outlines.json')); R = json.load(open('regions.json'))
P = np.array(O['ps5']['outline']); B = np.array(R['ps5_center'])
def chain(poly, i, j):
    n = len(poly); out = [i]; k = i
    while k != j:
        k = (k + 1) % n; out.append(k)
    return out
left = np.where(B[:, 0] < 500)[0]; right = np.where(B[:, 0] > 500)[0]
bl = left[np.argmax(B[left, 1])]; br = right[np.argmax(B[right, 1])]
# lower chain of B between the tips: the one that does NOT contain B's topmost point
top_b = int(np.argmin(B[:, 1]))
c1 = chain(B, bl, br); c2 = chain(B, br, bl)
low_lr = c1 if top_b not in c1 else c2[::-1]   # indices from bl to br along the bottom
pl = int(np.argmin(((P - B[bl]) ** 2).sum(1))); pr = int(np.argmin(((P - B[br]) ** 2).sum(1)))
top_p = int(np.argmin(P[:, 1]))
k1 = chain(P, pl, pr); k2 = chain(P, pr, pl)
if top_p in k1:      # keep pl -> (top) -> pr, then come back pr -> pl along the bottom
    new = [P[i] for i in k1] + [B[i] for i in low_lr[::-1][1:-1]]
else:                # keep pr -> (top) -> pl, then pl -> pr along the bottom
    new = [P[i] for i in k2] + [B[i] for i in low_lr[1:-1]]
new = np.array(new)
print('kept', len(new), 'y range', new[:, 1].min(), new[:, 1].max())
O['ps5']['outline'] = [[round(float(a), 1), round(float(b), 1)] for a, b in new]
json.dump(O, open('outlines.json', 'w'))
