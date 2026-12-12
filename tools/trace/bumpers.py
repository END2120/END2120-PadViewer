import os, sys
PHOTOS = os.environ.get("PADVIEWER_PHOTOS", "photos")
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import cv2, numpy as np, json
from check import canvas_photo
from outline import contour_points
O = json.load(open('outlines.json'))
K = 4
def sil(n):
    m = np.zeros((720 * K, 1000 * K), np.uint8)
    cv2.fillPoly(m, [(np.array(O[n]['outline']) * K).astype(np.int32)], 255)
    return m
def poly_of(m, smooth=1.5, eps=0.4):
    n, lab, st, _ = cv2.connectedComponentsWithStats(m)
    i = 1 + np.argmax(st[1:, cv2.CC_STAT_AREA])
    m = np.where(lab == i, 255, 0).astype(np.uint8)
    pts = contour_points(m, smooth * K)
    ap = cv2.approxPolyDP(pts.astype(np.float32).reshape(-1, 1, 2), eps * K, True)[:, 0, :]
    return [[round(float(a) / K, 1), round(float(b) / K, 1)] for a, b in ap]
out = {}
# PS4: grey L1 cap above the body's top edge
c = canvas_photo('ps4', K); s = sil('ps4')
reg = np.zeros_like(s); reg[:151 * K, 130 * K:300 * K] = 255
out['ps4'] = poly_of(s & reg)
# PS5: black bumper in the top-left
c = canvas_photo('ps5', K); s = sil('ps5')
dark = ((c.max(axis=2) < 110).astype(np.uint8) * 255)
reg = np.zeros_like(s); reg[:178 * K, 120 * K:320 * K] = 255
m = cv2.morphologyEx(dark & reg, cv2.MORPH_CLOSE, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (9, 9)))
out['ps5'] = poly_of(m & s)
# Xbox / Vader: band along the top edge, above a measured boundary
for n, line in [('xbox', [(130, 300), (160, 238), (190, 200), (230, 172), (290, 156), (340, 150), (372, 149), (372, 0), (0, 0), (0, 300)]),
                ('vader', [(140, 290), (170, 220), (205, 182), (250, 158), (310, 144), (360, 139), (388, 139), (388, 0), (0, 0), (0, 290)])]:
    s = sil(n)
    reg = np.zeros_like(s)
    cv2.fillPoly(reg, [(np.array(line) * K).astype(np.int32)], 255)
    out[n] = poly_of(s & reg)
for k, v in out.items():
    a = np.array(v); print(k, len(v), a.min(0), a.max(0))
json.dump(out, open('bumpers.json', 'w'))
