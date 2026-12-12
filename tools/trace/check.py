import os, sys
PHOTOS = os.environ.get("PADVIEWER_PHOTOS", "photos")
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import cv2, numpy as np, json
O = json.load(open('outlines.json'))
def canvas_photo(n, k=1.0):
    r = O[n]
    im = cv2.imread('' + PHOTOS + '/%s.jpg' % n)
    s, ox, oy = r['scale'] * k, r['ox'] * k, r['oy'] * k
    M = np.float32([[s, 0, ox], [0, s, oy]])
    return cv2.warpAffine(im, M, (int(1000 * k), int(720 * k)), flags=cv2.INTER_AREA, borderValue=(255, 255, 255))
if __name__ == '__main__':
    tiles = []
    k = 0.6
    for n in ['ps4', 'ps5', 'xbox', 'vader']:
        c = canvas_photo(n, k)
        pts = (np.array(O[n]['outline']) * k).astype(np.int32)
        cv2.polylines(c, [pts], True, (0, 0, 255), 1, cv2.LINE_AA)
        tiles.append(c)
    cv2.imwrite('check.png', np.vstack([np.hstack(tiles[:2]), np.hstack(tiles[2:])]))
