"""Builds app/src/main/assets/suburban_routes.json from the community GTFS of Niš (gitlab.com/vekejsn/gtfs-generators).

usage: python3 build_suburban.py <unzipped gtfs dir> <gtfs_routes.json of the city> <out json> <numbers, comma separated>
"""
import collections
import csv
import json
import math
import re
import sys

src, city_path, out, wanted = sys.argv[1], sys.argv[2], sys.argv[3], set(sys.argv[4].split(","))


def rd(name):
    return csv.DictReader(open(f"{src}/{name}", encoding="utf-8-sig"))


def dist(a, b):
    return math.hypot((a[0] - b[0]) * 111320, (a[1] - b[1]) * 111320 * math.cos(math.radians(43.3)))


def clean(name):
    """"Čamurlija ( ka gradu)" → "Čamurlija" (the side of the street is known from the position)"""
    n = re.sub(r"\s*\((?!na zahtev)[^)]*\)\s*$", "", name.strip())
    n = re.sub(r"\s*\(na zahtev\)\s*(\([^)]*\))?\s*$", "", n)
    return re.sub(r"\s*\([^)]*\)\s*$", "", n).strip()


def norm(number):
    return number.replace(" ", "").upper()


def minutes(t):
    h, m = t.split(":")[:2]
    return int(h) * 60 + int(m)


routes = {r["route_id"]: r for r in rd("routes.txt")}
stops = {s["stop_id"]: (clean(s["stop_name"]), float(s["stop_lat"]), float(s["stop_lon"])) for s in rd("stops.txt")}
trips = {t["trip_id"]: t for t in rd("trips.txt")}
shapes = collections.defaultdict(list)
for p in rd("shapes.txt"):
    shapes[p["shape_id"]].append((int(float(p["shape_pt_sequence"])), float(p["shape_pt_lat"]), float(p["shape_pt_lon"])))
seq = collections.defaultdict(list)
for x in rd("stop_times.txt"):
    seq[x["trip_id"]].append((int(x["stop_sequence"]), x["stop_id"], x["departure_time"] or x["arrival_time"]))

# The same stop has a slightly different position here and in the city's data: use the city's one
city = [(s["name"], s["lat"], s["lon"]) for rs in json.load(open(city_path, encoding="utf-8"))["lines"].values()
        for r in rs for w in [r] + r.get("variants", []) for s in w["stops"]]


def snap(name, lat, lon):
    key = re.sub(r"\W", "", name.lower())[:5]
    near = [(dist((lat, lon), (c[1], c[2])), c) for c in city if re.sub(r"\W", "", c[0].lower())[:5] == key]
    d, c = min(near, default=(1e9, None), key=lambda x: x[0])
    return (c[1], c[2]) if d <= 20 else (round(lat, 6), round(lon, 6))


snapped = {i: snap(*s) for i, s in stops.items()}


def simplify(pts, tol=8.0):
    if len(pts) < 3:
        return pts
    a, b = pts[0], pts[-1]
    k = math.cos(math.radians(43.3))
    ax, ay, bx, by = a[1] * k, a[0], b[1] * k, b[0]
    worst, at = 0, 0
    for i, p in enumerate(pts[1:-1], 1):
        px, py = p[1] * k, p[0]
        l2 = (bx - ax) ** 2 + (by - ay) ** 2
        t = 0 if l2 == 0 else max(0, min(1, ((px - ax) * (bx - ax) + (py - ay) * (by - ay)) / l2))
        d = math.hypot(ax + t * (bx - ax) - px, ay + t * (by - ay) - py) * 111320
        if d > worst:
            worst, at = d, i
    if worst <= tol:
        return [a, b]
    return simplify(pts[: at + 1], tol)[:-1] + simplify(pts[at:], tol)


sys.setrecursionlimit(20000)
CENTER = (43.3213, 21.8957)
groups = collections.defaultdict(list)
for tid, t in trips.items():
    r = routes[t["route_id"]]
    n = norm(r["route_short_name"])
    if n not in wanted or not seq[tid]:
        continue
    s = sorted(seq[tid])
    ids = tuple(i for _, i, _ in s)
    first, last = stops[ids[0]], stops[ids[-1]]
    out_bound = dist(first[1:], CENTER) < dist(last[1:], CENTER)
    groups[(n, out_bound, ids)].append((tid, s))

lines = collections.defaultdict(list)
for n in sorted(wanted):
    for out_bound in (True, False):
        ways = []
        for (gn, go, ids), ts in groups.items():
            if gn != n or go != out_bound:
                continue
            s = ts[0][1]
            start = minutes(s[0][2])
            shape = [(a, b) for _, a, b in sorted(shapes[trips[ts[0][0]]["shape_id"]])]
            ways.append((len(ts), {
                "name": routes[trips[ts[0][0]]["route_id"]]["route_long_name"],
                "from": stops[ids[0]][0], "to": stops[ids[-1]][0],
                "segments": [[[round(lo, 5), round(la, 5)] for la, lo in simplify(shape)]] if shape else [],
                "stops": [{"name": stops[i][0], "lat": snapped[i][0], "lon": snapped[i][1], "offset": minutes(t) - start} for _, i, t in s],
                "byTime": sorted({f"{minutes(x[1][0][2]) // 60:02d}:{minutes(x[1][0][2]) % 60:02d}" for x in ts}),
            }))
        if ways:
            ways.sort(key=lambda w: -w[0])
            main = ways[0][1]
            if len(ways) > 1:
                main["variants"] = [w for _, w in ways[1:]]
            lines[n].append(main)
json.dump({"source": "DJP Niš via vekejsn/gtfs-generators", "lines": lines}, open(out, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
for n in sorted(lines):
    print(n, " | ".join(f"{r['from']} > {r['to']} ({len(r['stops'])} stops, +{len(r.get('variants', []))})" for r in lines[n]))
print("missing:", sorted(wanted - set(lines)))
