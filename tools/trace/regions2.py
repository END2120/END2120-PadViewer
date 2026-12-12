import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
PHOTOS = os.environ.get("PADVIEWER_PHOTOS", "photos")
import cv2, numpy as np, json
from outline2 import to_canvas, symmetric, dense_contour, resample, smooth, mirror_avg_closed, K
O = json.load(open('outlines2.json'))
R = json.load(open('regions2_partial.json'))

def photo(n):
    o = O[n]
    im = cv2.imread(PHOTOS + '/%s.jpg' % n)
    return to_canvas(im, o['scale'], o['ox'], o['oy'], cv2.INTER_CUBIC, (255, 255, 255))

def sil(n):
    m = np.zeros((720 * K, 1000 * K), np.uint8)
    cv2.fillPoly(m, [(np.array(O[n]['outline']) * K).astype(np.int32)], 255)
    return m

def largest(m, near=None):
    n, lab, st, cen = cv2.connectedComponentsWithStats(m)
    if near is None: i = 1 + np.argmax(st[1:, cv2.CC_STAT_AREA])
    else: i = 1 + int(np.argmin([np.hypot(*(cen[j] - near)) if st[j, 4] > 200 else 1e9 for j in range(1, n)]))
    return np.where(lab == i, 255, 0).astype(np.uint8)

def closed_shape(m, sigma, step):
    c = smooth(dense_contour(m), sigma)
    return resample(c, step).round(1).tolist()

out = {'ps5_center': R['ps5_center']}
kk = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (9, 9))

# PS5 light strip (left), centre line, smoothed
p = photo('ps5')
hsv = cv2.cvtColor(p, cv2.COLOR_BGR2HSV)
blue = ((hsv[:, :, 0] > 95) & (hsv[:, :, 0] < 130) & (hsv[:, :, 1] > 90) & (hsv[:, :, 2] > 120)).astype(np.uint8) * 255
blue = cv2.morphologyEx(blue, cv2.MORPH_CLOSE, kk)
blue = largest(np.where(np.arange(blue.shape[1])[None, :] < 500 * K, blue, 0).astype(np.uint8))
ys, xs = np.nonzero(blue)
line = []
for y in range(ys.min(), ys.max() + 1, K):
    row = xs[ys == y]
    if len(row): line.append([row.mean() / K, y / K])
line = smooth(np.array(line), 4.0, spacing=1.0, closed=False)
out['ps5_strip'] = resample(line, 4.0, closed=False).round(1).tolist()

# Vader V panel
v = photo('vader')
g = v.min(axis=2).astype(np.int16)
m = ((g > 115) & (g < 200)).astype(np.uint8) * 255
tri = np.zeros_like(m)
cv2.fillPoly(tri, [np.array([[320 * K, 110 * K], [680 * K, 110 * K], [500 * K, 300 * K]], np.int32)], 255)
m = cv2.morphologyEx(m & tri, cv2.MORPH_CLOSE, kk, iterations=3)
m = largest(m, near=np.array([500 * K, 180 * K]))
h, w = m.shape; ff = m.copy(); mm = np.zeros((h + 2, w + 2), np.uint8)
cv2.floodFill(ff, mm, (0, 0), 255); m = m | cv2.bitwise_not(ff)
m = m & cv2.erode(sil('vader'), kk)
m = symmetric(cv2.GaussianBlur(m.astype(np.float32) / 255, (0, 0), 1.0))
out['vader_panel'] = closed_shape(m, 2.5, 3.0)

# Vader trim (LED strip): centre line of the gold band, left half to the centre
hsv = cv2.cvtColor(v, cv2.COLOR_BGR2HSV)
gold = ((hsv[:, :, 0] > 8) & (hsv[:, :, 0] < 30) & (hsv[:, :, 1] > 80) & (hsv[:, :, 2] > 120)).astype(np.uint8) * 255
gold[: 480 * K] = 0
gold = cv2.morphologyEx(gold, cv2.MORPH_CLOSE, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (15, 15)))
gm = largest(gold)
gm = np.maximum(gm, gm[:, ::-1])
# centre line by thinning-free approach: walk along the band using the distance transform ridge
ys, xs = np.nonzero(gm)
pts = []
for x in range(xs.min(), 500 * K + 1, 2 * K):
    col = ys[(xs >= x - K) & (xs <= x + K)]
    if len(col): pts.append([x / K, (col.min() + col.max()) / 2 / K])
pts = np.array(pts)
# the steep ends: a column cut overestimates; use row-wise centres where the band is steep
steep = []
for y in range(int(pts[0, 1] * K), int(pts[:, 1].max() * K) + 1, 2 * K):
    row = xs[(ys >= y - K) & (ys <= y + K) & (xs < 340 * K)]
    if len(row): steep.append([(row.min() + row.max()) / 2 / K, y / K])
steep = np.array(steep)
# merge: use row-wise centres where the band is steeper than 45 degrees
d = np.gradient(pts[:, 1]) / np.gradient(pts[:, 0])
flat = pts[np.abs(d) < 1.0]
allp = np.vstack([steep[steep[:, 0] < flat[:, 0].min() + 2], flat])
allp = allp[np.argsort(-allp[:, 1] + allp[:, 0] * 1e-3)]  # from the low end up towards the centre
order = [0]
rest = list(range(1, len(allp)))
while rest:   # nearest-neighbour ordering
    last = allp[order[-1]]
    j = min(rest, key=lambda r: np.hypot(*(allp[r] - last)))
    order.append(j); rest.remove(j)
tr = allp[order]
tr = resample(tr, 1.0, closed=False)
tr = smooth(tr, 6.0, spacing=1.0, closed=False)
# force the end exactly on the axis, level
tr = tr[tr[:, 0] <= 500]
tr = np.vstack([tr, [[500, tr[-1, 1]]]])
out['vader_trim'] = resample(tr, 5.0, closed=False).round(1).tolist()
widths = []
dist = cv2.distanceTransform(gm, cv2.DIST_L2, 5) / K
print('trim from', out['vader_trim'][0], 'to', out['vader_trim'][-1], 'half width ~%.1f' % np.percentile(dist[gm > 0], 95))

# bumpers (left)
def bump(n, region_pts=None, rect=None, dark=False):
    s = sil(n)
    reg = np.zeros_like(s)
    if rect: reg[int(rect[1] * K):int(rect[3] * K), int(rect[0] * K):int(rect[2] * K)] = 255
    if region_pts: cv2.fillPoly(reg, [(np.array(region_pts) * K).astype(np.int32)], 255)
    m = s & reg
    if dark:
        c = photo(n)
        dm = ((c.max(axis=2) < 110).astype(np.uint8) * 255)
        dm = cv2.morphologyEx(dm, cv2.MORPH_CLOSE, kk)
        m = m & dm
    m = largest(m)
    return closed_shape(m, 2.0, 3.0)
out['ps4_l1'] = bump('ps4', rect=(130, 0, 300, 151))
out['ps5_l1'] = bump('ps5', rect=(120, 0, 320, 178), dark=True)
out['xbox_lb'] = bump('xbox', region_pts=[(130, 300), (160, 238), (190, 200), (230, 172), (290, 156), (340, 150), (372, 149), (372, 0), (0, 0), (0, 300)])
out['vader_lb'] = bump('vader', region_pts=[(140, 290), (170, 220), (205, 182), (250, 158), (310, 144), (360, 139), (388, 139), (388, 0), (0, 0), (0, 290)])
for k, val in out.items(): print(k, len(val))
json.dump(out, open('regions2.json', 'w'))
