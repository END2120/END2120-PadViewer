import os, sys
PHOTOS = os.environ.get("PADVIEWER_PHOTOS", "photos")
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import cv2, numpy as np, json
from check import canvas_photo
from outline import symmetrize, contour_points

def largest(m, near=None):
    n, lab, st, cen = cv2.connectedComponentsWithStats(m)
    if near is None:
        i = 1 + np.argmax(st[1:, cv2.CC_STAT_AREA])
    else:
        d = [np.hypot(*(cen[j] - near)) if st[j, cv2.CC_STAT_AREA] > 200 else 1e9 for j in range(1, n)]
        i = 1 + int(np.argmin(d))
    return np.where(lab == i, 255, 0).astype(np.uint8)

def to_poly(m, smooth, eps=0.35):
    pts = contour_points(m, smooth)
    ap = cv2.approxPolyDP(pts.astype(np.float32).reshape(-1, 1, 2), eps, True)[:, 0, :]
    return [[round(float(a), 1), round(float(b), 1)] for a, b in ap]

out = {}
K = 4  # trace at 4x canvas resolution for precision
def cv(n):
    return canvas_photo(n, K)

# PS5 black centre: dark pixels, fill holes (sticks/buttons inside), symmetric
p = cv('ps5')
d = 255 - p.max(axis=2).astype(np.int16)
m = (d > 150).astype(np.uint8) * 255
k = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (9, 9))
m = cv2.morphologyEx(m, cv2.MORPH_CLOSE, k, iterations=3)
m = largest(m, near=np.array([500 * K, 420 * K]))
h, w = m.shape
ff = m.copy(); mm = np.zeros((h + 2, w + 2), np.uint8)
cv2.floodFill(ff, mm, (0, 0), 255); m = m | cv2.bitwise_not(ff)
m = cv2.morphologyEx(m, cv2.MORPH_OPEN, k, iterations=2)
ms, axis, iou = symmetrize(m)
poly = to_poly(ms, 3.0 * K, 0.35 * K)
out['ps5_center'] = [[x / K, y / K] for x, y in poly]
print('ps5 centre axis %.1f iou %.3f pts %d' % (axis / K, iou, len(poly)))

# PS5 light strips: saturated blue
hsv = cv2.cvtColor(p, cv2.COLOR_BGR2HSV)
blue = ((hsv[:, :, 0] > 95) & (hsv[:, :, 0] < 130) & (hsv[:, :, 1] > 90) & (hsv[:, :, 2] > 120)).astype(np.uint8) * 255
blue = cv2.morphologyEx(blue, cv2.MORPH_CLOSE, k)
n, lab, st, cen = cv2.connectedComponentsWithStats(blue)
strips = sorted([j for j in range(1, n) if st[j, cv2.CC_STAT_AREA] > 300 * K], key=lambda j: cen[j][0])
left = np.where(lab == strips[0], 255, 0).astype(np.uint8)
ys, xs = np.nonzero(left)
line = []
for y in range(ys.min(), ys.max() + 1, 2 * K):
    row = xs[ys == y]
    if len(row): line.append([round(float(row.mean()) / K, 1), round(y / K, 1)])
out['ps5_strip'] = line
widths = [(xs[ys == y].max() - xs[ys == y].min() + 1) / K for y in range(ys.min(), ys.max() + 1, 4 * K) if (ys == y).any()]
print('ps5 strip', line[0], line[-1], 'width ~%.1f' % np.median(widths))

# Vader V panel: grey (lighter than the body) at the top centre
v = cv('vader')
g = v.min(axis=2).astype(np.int16)
m = ((g > 115) & (g < 200)).astype(np.uint8) * 255
tri = np.zeros_like(m)
cv2.fillPoly(tri, [np.array([[320 * K, 110 * K], [680 * K, 110 * K], [500 * K, 300 * K]], np.int32)], 255)
m = m & tri
m = cv2.morphologyEx(m, cv2.MORPH_CLOSE, k, iterations=3)
m = largest(m, near=np.array([500 * K, 180 * K]))
ff = m.copy(); mm = np.zeros((m.shape[0] + 2, m.shape[1] + 2), np.uint8)
cv2.floodFill(ff, mm, (0, 0), 255); m = m | cv2.bitwise_not(ff)
ms, axis, iou = symmetrize(m)
poly = to_poly(ms, 2.0 * K, 0.6 * K)
out['vader_panel'] = [[x / K, y / K] for x, y in poly]
print('vader panel pts', len(poly), 'bbox', np.array(out['vader_panel']).min(0), np.array(out['vader_panel']).max(0))

# Vader gold trim along the lower edge: gold hue, below the sticks
hsv = cv2.cvtColor(v, cv2.COLOR_BGR2HSV)
gold = ((hsv[:, :, 0] > 8) & (hsv[:, :, 0] < 30) & (hsv[:, :, 1] > 80) & (hsv[:, :, 2] > 120)).astype(np.uint8) * 255
gold[: int(480 * K), :] = 0
gold = cv2.morphologyEx(gold, cv2.MORPH_CLOSE, k)
gm = largest(gold)
ys, xs = np.nonzero(gm)
# centreline: for each x column, mean y (trim is roughly horizontal in the middle, steep at the ends)
pts = []
for x in range(xs.min(), xs.max() + 1, 3 * K):
    col = ys[xs == x]
    if len(col): pts.append([x / K, float(col.mean()) / K])
pts = np.array(pts)
# symmetrize around 500
mir = pts.copy(); mir[:, 0] = 1000 - mir[:, 0]
allp = np.vstack([pts, mir])
xs_u = np.arange(np.ceil(allp[:, 0].min()), 500.1, 6)
ys_u = np.interp(xs_u, np.sort(pts[:, 0]), pts[np.argsort(pts[:, 0]), 1])
ys_m = np.interp(1000 - xs_u, np.sort(pts[:, 0]), pts[np.argsort(pts[:, 0]), 1])
yy = (ys_u + ys_m) / 2
# smooth out bumps from the back buttons that sit right under the trim
kk = np.exp(-0.5 * (np.arange(-6, 7) / 3.0) ** 2); kk /= kk.sum()
pad = np.concatenate([np.full(6, yy[0]), yy, yy[::-1][:6]])
yy = np.convolve(pad, kk, 'valid')
out['vader_trim'] = [[round(float(a), 1), round(float(b), 1)] for a, b in zip(xs_u, yy)]
tw = [(ys[xs == x].max() - ys[xs == x].min() + 1) / K for x in range(int(480 * K), int(520 * K), K) if (xs == x).any()]
print('vader trim from', out['vader_trim'][0], 'to', out['vader_trim'][-1], 'thickness ~%.1f' % np.median(tw))

json.dump(out, open('regions.json', 'w'))
