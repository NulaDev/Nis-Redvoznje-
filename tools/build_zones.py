#!/usr/bin/env python3
"""
Builds app/src/main/assets/zones.geojson: the outline of fare Zone I and Zone II
(GTFS stops.txt zone_id), drawn as the merged outline of a circle around every stop.

Usage: python3 build_zones.py <gtfs dir> <out geojson>
"""
import csv, json, math, sys
import numpy as np
from skimage import measure

RADIUS_M = 380      # circle around each stop
STEP_M = 25         # grid resolution
gtfs, out = sys.argv[1], sys.argv[2]
stops = list(csv.DictReader(open(f"{gtfs}/stops.txt", encoding="utf-8-sig")))
lat0 = sum(float(s["stop_lat"]) for s in stops) / len(stops)
kx = 111320 * math.cos(math.radians(lat0))   # metres per degree lon
ky = 111320                                   # metres per degree lat

def simplify(pts, tol):
    """Douglas-Peucker in metres."""
    if len(pts) < 3:
        return pts
    a, b = np.array(pts[0]), np.array(pts[-1])
    ab = b - a
    n = np.hypot(*ab) or 1e-9
    dmax, idx = 0, 0
    for i in range(1, len(pts) - 1):
        p = np.array(pts[i])
        d = abs(ab[0] * (a[1] - p[1]) - ab[1] * (a[0] - p[0])) / n
        if d > dmax:
            dmax, idx = d, i
    if dmax > tol:
        return simplify(pts[: idx + 1], tol)[:-1] + simplify(pts[idx:], tol)
    return [pts[0], pts[-1]]

features = []
for zone in ("I", "II"):
    xs = np.array([float(s["stop_lon"]) * kx for s in stops if s["zone_id"] == zone])
    ys = np.array([float(s["stop_lat"]) * ky for s in stops if s["zone_id"] == zone])
    if len(xs) == 0:
        continue
    pad = RADIUS_M * 2
    gx = np.arange(xs.min() - pad, xs.max() + pad, STEP_M)
    gy = np.arange(ys.min() - pad, ys.max() + pad, STEP_M)
    X, Y = np.meshgrid(gx, gy)
    field = np.full(X.shape, 1e9)
    for x, y in zip(xs, ys):
        field = np.minimum(field, np.hypot(X - x, Y - y))
    for c in measure.find_contours(field, RADIUS_M):
        pts = [(gx[0] + col * STEP_M, gy[0] + row * STEP_M) for row, col in c]
        h = len(pts) // 2   # closed ring: simplify the two halves separately
        pts = simplify(pts[: h + 1], 6)[:-1] + simplify(pts[h:], 6)
        if len(pts) < 4:
            continue
        coords = [[round(x / kx, 6), round(y / ky, 6)] for x, y in pts]
        features.append({
            "type": "Feature",
            "properties": {"zone": zone, "label": "Zona " + zone},
            "geometry": {"type": "LineString", "coordinates": coords},
        })

# Drop holes (rings lying inside another ring of the same zone): only outer edges are drawn.
from matplotlib.path import Path
def inside(inner, outer):
    return Path(outer).contains_point(inner[0]) and len(outer) > len(inner)
features = [
    f for f in features
    if not any(
        g is not f and g["properties"]["zone"] == f["properties"]["zone"]
        and inside(f["geometry"]["coordinates"], g["geometry"]["coordinates"])
        for g in features
    )
]

json.dump({"type": "FeatureCollection", "features": features}, open(out, "w"), separators=(",", ":"))
print(out, len(features), "outlines")
