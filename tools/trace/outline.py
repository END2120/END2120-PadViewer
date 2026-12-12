import os, sys
PHOTOS = os.environ.get("PADVIEWER_PHOTOS", "photos")
import cv2, numpy as np, json
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from mask2 import fg_mask

def ps5_mask(im):
    P = 20
    imp = cv2.copyMakeBorder(im, P, P, P, P, cv2.BORDER_CONSTANT, value=(255, 255, 255))
    g = cv2.GaussianBlur(cv2.cvtColor(imp, cv2.COLOR_BGR2GRAY), (3, 3), 0)
    e = cv2.Canny(g, 30, 90)
    k = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (5, 5))
    m = cv2.morphologyEx(e, cv2.MORPH_CLOSE, k, iterations=2)
    h, w = m.shape
    ff = m.copy(); mm = np.zeros((h + 2, w + 2), np.uint8)
    cv2.floodFill(ff, mm, (0, 0), 255)
    m = m | cv2.bitwise_not(ff)
    m = cv2.morphologyEx(m, cv2.MORPH_OPEN, k, iterations=2)
    n, lab, st, _ = cv2.connectedComponentsWithStats(m)
    big = 1 + np.argmax(st[1:, cv2.CC_STAT_AREA])
    return np.where(lab == big, 255, 0).astype(np.uint8)[P:-P, P:-P]

def symmetrize(m):
    """Average the mask with its mirror image about the best-fitting vertical axis."""
    h, w = m.shape
    f = (m > 127).astype(np.float32)
    best, bestd = -1, 0.0
    xs = np.nonzero(f.any(axis=0))[0]
    c0 = (xs[0] + xs[-1]) / 2.0
    for d in np.arange(-6, 6.01, 0.25):
        axis = c0 + d
        M = np.float32([[-1, 0, 2 * axis], [0, 1, 0]])
        fl = cv2.warpAffine(f, M, (w, h), flags=cv2.INTER_LINEAR)
        iou = (np.minimum(f, fl).sum()) / (np.maximum(f, fl).sum())
        if iou > best:
            best, bestd = iou, d
    axis = c0 + bestd
    M = np.float32([[-1, 0, 2 * axis], [0, 1, 0]])
    blur = cv2.GaussianBlur(f, (0, 0), 1.5)
    fl = cv2.warpAffine(blur, M, (w, h), flags=cv2.INTER_LINEAR)
    s = ((blur + fl) / 2 > 0.5).astype(np.uint8) * 255
    return s, axis, best

def contour_points(m, smooth_px):
    cs, _ = cv2.findContours(m, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)
    c = max(cs, key=cv2.contourArea)[:, 0, :].astype(np.float64)
    # resample evenly
    d = np.sqrt(((np.roll(c, -1, 0) - c) ** 2).sum(1))
    t = np.concatenate([[0], np.cumsum(d)])
    L = t[-1]
    n = int(L / 1.0)
    u = np.linspace(0, L, n, endpoint=False)
    cc = np.vstack([c, c[:1]])
    x = np.interp(u, t, cc[:, 0]); y = np.interp(u, t, cc[:, 1])
    # circular gaussian smoothing
    if smooth_px > 0:
        k = int(smooth_px * 3)
        g = np.exp(-0.5 * (np.arange(-k, k + 1) / smooth_px) ** 2); g /= g.sum()
        x = np.convolve(np.concatenate([x[-k:], x, x[:k]]), g, 'valid')
        y = np.convolve(np.concatenate([y[-k:], y, y[:k]]), g, 'valid')
    return np.stack([x, y], 1)

CFG = {
    'ps4': dict(T=20, smooth=4.0),
    'ps5': dict(smooth=2.5),
    'xbox': dict(T=70, smooth=1.5),
    'vader': dict(T=30, smooth=2.5),
}
TOP, MAXW, MAXH = 125.0, 940.0, 590.0

def process(name):
    im = cv2.imread('' + PHOTOS + '/%s.jpg' % name)
    cfg = CFG[name]
    m = ps5_mask(im) if name == 'ps5' else fg_mask(im, cfg['T'])
    if name == 'xbox':
        # drop the floor-shadow blobs under the grips: open with a wider kernel
        k = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (9, 9))
        m = cv2.morphologyEx(m, cv2.MORPH_OPEN, k)
    ms, axis, iou = symmetrize(m)
    pts = contour_points(ms, cfg['smooth'])
    x0, y0 = pts[:, 0].min(), pts[:, 1].min()
    x1, y1 = pts[:, 0].max(), pts[:, 1].max()
    s = min(MAXW / (x1 - x0), MAXH / (y1 - y0))
    ox = 500 - axis * s
    oy = TOP - y0 * s
    cpts = np.stack([pts[:, 0] * s + ox, pts[:, 1] * s + oy], 1)
    # simplify for storage
    ap = cv2.approxPolyDP(cpts.astype(np.float32).reshape(-1, 1, 2), 0.35, True)[:, 0, :]
    return dict(name=name, w=im.shape[1], h=im.shape[0], axis=float(axis), iou=float(iou), scale=float(s),
                ox=float(ox), oy=float(oy), bbox=[float(x0), float(y0), float(x1), float(y1)],
                outline=[[round(float(a), 1), round(float(b), 1)] for a, b in ap], mask=ms)

if __name__ == '__main__':
    out = {}
    for n in ['ps4', 'ps5', 'xbox', 'vader']:
        r = process(n)
        cv2.imwrite('sym_%s.png' % n, r.pop('mask'))
        out[n] = r
        print(n, 'axis %.2f iou %.4f scale %.4f pts %d' % (r['axis'], r['iou'], r['scale'], len(r['outline'])),
              'canvas bbox', [round(v * r['scale'] + (r['ox'] if i % 2 == 0 else r['oy']), 1) for i, v in enumerate(r['bbox'])])
    json.dump(out, open('outlines.json', 'w'))
