import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
PHOTOS = os.environ.get("PADVIEWER_PHOTOS", "photos")
import cv2, numpy as np, json
from mask2 import fg_mask
from outline import ps5_mask

K = 4                     # trace at 4 px per skin unit
TOP, MAXW, MAXH = 125.0, 940.0, 590.0
STEP = 4.0                # stored point spacing, skin units

def raw_mask(name, im):
    if name == 'ps5': return ps5_mask(im)
    T = {'ps4': 20, 'xbox': 70, 'vader': 30}[name]
    return fg_mask(im, T)

def best_axis(m):
    f = (m > 127).astype(np.float32)
    h, w = f.shape
    xs = np.nonzero(f.any(axis=0))[0]
    c0 = (xs[0] + xs[-1]) / 2.0
    best, bd = -1, 0
    for d in np.arange(-8, 8.01, 0.25):
        M = np.float32([[-1, 0, 2 * (c0 + d)], [0, 1, 0]])
        fl = cv2.warpAffine(f, M, (w, h))
        iou = np.minimum(f, fl).sum() / np.maximum(f, fl).sum()
        if iou > best: best, bd = iou, d
    return c0 + bd

def placement(name, im, m):
    """Scale/offset putting the photo into skin space: symmetry axis at x=500, top at TOP."""
    axis = best_axis(m)
    ys, xs = np.nonzero(m)
    x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    s = min(MAXW / (x1 - x0), MAXH / (y1 - y0))
    return s, 500 - axis * s, TOP - y0 * s

def to_canvas(img, s, ox, oy, interp=cv2.INTER_LINEAR, border=0):
    M = np.float32([[s * K, 0, ox * K], [0, s * K, oy * K]])
    return cv2.warpAffine(img, M, (int(1000 * K), int(720 * K)), flags=interp, borderValue=border)

def symmetric(mf):
    fl = mf[:, ::-1]                      # axis is x=500 -> column 2000 at K=4 (width 4000)
    return ((mf + fl) / 2 > 0.5).astype(np.uint8) * 255

def dense_contour(m):
    cs, _ = cv2.findContours(m, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)
    c = max(cs, key=cv2.contourArea)[:, 0, :].astype(np.float64) / K
    return resample(c, 0.5, closed=True)

def resample(c, step, closed=True):
    cc = np.vstack([c, c[:1]]) if closed else c
    d = np.sqrt(((np.diff(cc, axis=0)) ** 2).sum(1))
    t = np.concatenate([[0], np.cumsum(d)])
    n = max(3, int(round(t[-1] / step)))
    u = np.linspace(0, t[-1], n, endpoint=not closed)
    return np.stack([np.interp(u, t, cc[:, 0]), np.interp(u, t, cc[:, 1])], 1)

def smooth(c, sigma_units, spacing=0.5, closed=True):
    if sigma_units <= 0: return c
    sg = sigma_units / spacing
    k = int(sg * 3)
    g = np.exp(-0.5 * (np.arange(-k, k + 1) / sg) ** 2); g /= g.sum()
    out = []
    for i in range(2):
        v = c[:, i]
        if closed: p = np.concatenate([v[-k:], v, v[:k]])
        else: p = np.concatenate([np.full(k, v[0]), v, np.full(k, v[-1])])
        out.append(np.convolve(p, g, 'valid'))
    return np.stack(out, 1)

def mirror_avg_closed(c):
    """Make a closed contour exactly symmetric by averaging with its mirror (via mask)."""
    m = np.zeros((720 * K, 1000 * K), np.uint8)
    cv2.fillPoly(m, [(c * K).astype(np.int32)], 255)
    m = symmetric(cv2.GaussianBlur(m.astype(np.float32) / 255, (0, 0), 1.0))
    return dense_contour(m)

def chain(n, i, j):
    out = [i]; k = i
    while k != j:
        k = (k + 1) % n; out.append(k)
    return out

PLACEMENT = {'ps4': (0.390212, 0.919, 95.734), 'ps5': (1.72043, -2.366, 69.939), 'xbox': (1.634349, 61.177, 125.0), 'vader': (0.856088, 72.812, 122.643)}

out = {}
regions = {}
for name in ['ps4', 'ps5', 'xbox', 'vader']:
    im = cv2.imread(PHOTOS + '/%s.jpg' % name)
    m0 = raw_mask(name, im)
    # placement the button positions were measured in (axis at x=500, top at y=125)
    s, ox, oy = PLACEMENT[name]
    mc = to_canvas(m0.astype(np.float32) / 255, s, ox, oy)
    if name == 'xbox':
        # drop floor-shadow specks (tiny, detached) but keep the pointed grip tips
        mb = (mc > 0.5).astype(np.uint8)
        n, lab, st, _ = cv2.connectedComponentsWithStats(mb)
        big = 1 + np.argmax(st[1:, cv2.CC_STAT_AREA])
        mc = (lab == big).astype(np.float32)
    m = symmetric(cv2.GaussianBlur(mc, (0, 0), 1.0))
    if name == 'vader':
        # remove the back paddles / back buttons that hang below the gold trim:
        # flood from the gap upwards; the (closed, mirrored) trim is the barrier
        photo = to_canvas(im, s, ox, oy, cv2.INTER_CUBIC, (255, 255, 255))
        hsv = cv2.cvtColor(photo, cv2.COLOR_BGR2HSV)
        gold = ((hsv[:, :, 0] > 8) & (hsv[:, :, 0] < 30) & (hsv[:, :, 1] > 80) & (hsv[:, :, 2] > 120)).astype(np.uint8) * 255
        gold[: 480 * K] = 0
        gold = cv2.morphologyEx(gold, cv2.MORPH_CLOSE, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (15, 15)))
        n, lab, st, _ = cv2.connectedComponentsWithStats(gold)
        gm = (lab == 1 + np.argmax(st[1:, cv2.CC_STAT_AREA])).astype(np.uint8)
        gm = np.maximum(gm, gm[:, ::-1])
        gm = cv2.dilate(gm, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (5, 5)))
        ys, xs = np.nonzero(gm)
        yend = ys.max(); xl = xs[ys > yend - 8 * K].min(); xr = 1000 * K - xl
        allowed = (gm == 0).astype(np.uint8)
        allowed[yend + 2 * K:, :] = 0
        allowed[:, : xl + 2 * K] = 0
        allowed[:, xr - 2 * K:] = 0
        seed = (500 * K, 575 * K)
        ff = allowed.copy() * 255
        mm = np.zeros((ff.shape[0] + 2, ff.shape[1] + 2), np.uint8)
        cv2.floodFill(ff, mm, seed, 128)
        region = (ff == 128) & (m > 0)          # body pixels on the gap side of the trim
        hang = np.zeros_like(region)
        # back buttons: everything under the trim in the middle
        hang[:, 380 * K:620 * K] = region[:, 380 * K:620 * K]
        # paddles: hang away from the trim, while the textured grip strip hugs it
        dist = cv2.distanceTransform((gm == 0).astype(np.uint8), cv2.DIST_L2, 5) / K
        far = region & (dist > 14.0)
        far[yend - 2 * K:] = False
        hang |= far
        m = np.where(hang, 0, m).astype(np.uint8)
        n, lab, st, _ = cv2.connectedComponentsWithStats((m > 0).astype(np.uint8))
        m = ((lab == 1 + np.argmax(st[1:, cv2.CC_STAT_AREA])) * 255).astype(np.uint8)
        # shave the thin slivers left where the trim ends meet the grips (lower area only)
        lower = cv2.morphologyEx(m, cv2.MORPH_OPEN, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (49, 49)))
        m[540 * K:] = lower[540 * K:]
        print('vader cut: trim ends y %.1f x %.1f, removed %d px' % (yend / K, xl / K, hang.sum()))
    if name == 'xbox':
        # the photo loses the grip tips in highlight/shadow: cut at y=698 and cap with a half ellipse
        ycut = 698 * K
        m[ycut:, :] = 0
        row = np.nonzero(m[ycut - 1])[0]
        segs = np.split(row, np.where(np.diff(row) > 1)[0] + 1)
        for sg in segs:
            if len(sg) < 10: continue
            a, b = sg[0], sg[-1]
            cv2.ellipse(m, ((a + b) // 2, ycut - 1), ((b - a) // 2, 17 * K), 0, 0, 180, 255, -1)
    c = dense_contour(m)
    if name == 'ps5':
        # inner grip edges: use the crisp black centre boundary (the white edge is lost in shadow)
        photo = to_canvas(im, s, ox, oy, cv2.INTER_CUBIC, (255, 255, 255))
        dark = ((255 - photo.max(axis=2).astype(np.int16)) > 150).astype(np.uint8) * 255
        kk = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (17, 17))
        dark = cv2.morphologyEx(dark, cv2.MORPH_CLOSE, kk, iterations=3)
        n, lab, st, cen = cv2.connectedComponentsWithStats(dark)
        j = 1 + int(np.argmin([np.hypot(*(cen[i] - np.array([500 * K, 420 * K]))) if st[i, 4] > 1000 else 1e9 for i in range(1, n)]))
        bm = (lab == j).astype(np.uint8) * 255
        # fill holes (sticks, buttons) with a margin so the gap below stays connected to the outside
        P = 40
        bp = cv2.copyMakeBorder(bm, P, P, P, P, cv2.BORDER_CONSTANT, value=0)
        ff = bp.copy(); mm = np.zeros((bp.shape[0] + 2, bp.shape[1] + 2), np.uint8)
        cv2.floodFill(ff, mm, (0, 0), 255); bp = bp | cv2.bitwise_not(ff)
        bm = bp[P:-P, P:-P]
        bm = cv2.morphologyEx(bm, cv2.MORPH_OPEN, kk, iterations=2)
        bm = symmetric(cv2.GaussianBlur(bm.astype(np.float32) / 255, (0, 0), 1.0))
        B = dense_contour(bm)
        regions['ps5_center_dense'] = B
        # gap zone: below the black region's lower boundary between its two bottom tips
        left = np.where(B[:, 0] < 500)[0]; right = np.where(B[:, 0] > 500)[0]
        bl = left[np.argmax(B[left, 1])]; br = right[np.argmax(B[right, 1])]
        topb = int(np.argmin(B[:, 1]))
        c1 = chain(len(B), bl, br); c2 = chain(len(B), br, bl)
        low = c1 if topb not in c1 else c2[::-1]
        poly = np.vstack([B[low], [[B[br][0], 740], [B[bl][0], 740]]])
        gap = np.zeros_like(m)
        cv2.fillPoly(gap, [(poly * K).astype(np.int32)], 255)
        m = np.where(gap > 0, 0, m)
        m = np.maximum(m, bm)
        n, lab, st, _ = cv2.connectedComponentsWithStats((m > 0).astype(np.uint8))
        m = ((lab == 1 + np.argmax(st[1:, cv2.CC_STAT_AREA])) * 255).astype(np.uint8)
        c = dense_contour(m)
    c = smooth(c, 5.0)
    if name == 'vader':
        # where the paddles were removed the edge is one smooth curve: smooth it much more there
        strong = smooth(c, 16.0)
        def w_box(p):
            x = np.minimum(np.abs(p[:, 0] - 270), np.abs(p[:, 0] - 730))   # left / right inner grip
            dx = np.clip((x - 75) / 25, 0, 1)
            dy = np.clip((np.abs(p[:, 1] - 585) - 60) / 25, 0, 1)
            return (1 - np.maximum(dx, dy))[:, None]
        w = w_box(c)
        c = c * (1 - w) + strong * w
    c = mirror_avg_closed(c)
    c = smooth(c, 1.5)
    out[name] = dict(w=im.shape[1], h=im.shape[0], scale=float(s), ox=float(ox), oy=float(oy),
                     outline=resample(c, STEP).round(1).tolist())
    print(name, 'scale %.4f ox %.2f oy %.2f points %d' % (s, ox, oy, len(out[name]['outline'])))
    cv2.imwrite('m3_%s.png' % name, cv2.resize(m, None, fx=0.25, fy=0.25))
regions['ps5_center'] = resample(smooth(mirror_avg_closed(smooth(regions.pop('ps5_center_dense'), 4.0)), 1.0), STEP).round(1).tolist()
json.dump(out, open('outlines2.json', 'w'))
json.dump(regions, open('regions2_partial.json', 'w'))
