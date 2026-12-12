import os, sys
PHOTOS = os.environ.get("PADVIEWER_PHOTOS", "photos")
import cv2, numpy as np
PAD = 20
def fg_mask(im, T, close=5):
    im = cv2.copyMakeBorder(im, PAD, PAD, PAD, PAD, cv2.BORDER_CONSTANT, value=(255, 255, 255))
    d = 255 - im.min(axis=2).astype(np.int16)
    m = (d > T).astype(np.uint8) * 255
    k = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (close, close))
    m = cv2.morphologyEx(m, cv2.MORPH_CLOSE, k, iterations=2)
    h, w = m.shape
    ff = m.copy(); mm = np.zeros((h + 2, w + 2), np.uint8)
    cv2.floodFill(ff, mm, (0, 0), 255)
    m = m | cv2.bitwise_not(ff)
    m = cv2.morphologyEx(m, cv2.MORPH_OPEN, k, iterations=1)
    n, lab, stats, _ = cv2.connectedComponentsWithStats(m)
    big = 1 + np.argmax(stats[1:, cv2.CC_STAT_AREA])
    m = np.where(lab == big, 255, 0).astype(np.uint8)
    return m[PAD:-PAD, PAD:-PAD]
def show(name, im, m, out):
    vis = im.copy()
    cs, _ = cv2.findContours(m, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)
    cv2.drawContours(vis, cs, -1, (0, 0, 255), max(1, im.shape[1] // 500))
    s = 600 / im.shape[1]
    cv2.imwrite(out, cv2.resize(vis, None, fx=s, fy=s, interpolation=cv2.INTER_AREA))
    return cv2.boundingRect(cs[0])
if __name__ == '__main__':
    tiles = []
    for name, T in [('ps5', 12), ('ps5', 20), ('xbox', 45), ('vader', 30)]:
        im = cv2.imread('' + PHOTOS + '/%s.jpg' % name)
        m = fg_mask(im, T)
        out = 'm2_%s_%d.png' % (name, T)
        print(name, T, show(name, im, m, out))
        tiles.append(cv2.imread(out))
    H = max(x.shape[0] for x in tiles)
    tiles = [cv2.copyMakeBorder(x, 0, H - x.shape[0], 0, 0, cv2.BORDER_CONSTANT, value=(128, 128, 128)) for x in tiles]
    cv2.imwrite('masks2.png', np.vstack([np.hstack(tiles[:2]), np.hstack(tiles[2:])]))
