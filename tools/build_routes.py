"""Builds app/src/main/assets/gtfs_routes.json from the City of Niš GTFS feed.

usage: python3 build_routes.py <unzipped gtfs dir> <out json> <nis-gtfs-route-lin.geojson>
"""
import collections
import csv
import json
import sys

src, out, geo_path = sys.argv[1], sys.argv[2], sys.argv[3]


def rd(name):
    return list(csv.DictReader(open(f"{src}/{name}", encoding="utf-8-sig")))


routes = {r["route_id"]: r for r in rd("routes.txt")}
stops = {s["stop_id"]: s for s in rd("stops.txt")}
trips = rd("trips.txt")
shapes = collections.defaultdict(list)
for p in rd("shapes.txt"):
    shapes[p["shape_id"]].append(
        (int(p["shape_pt_sequence"]), round(float(p["shape_pt_lon"]), 6), round(float(p["shape_pt_lat"]), 6))
    )
times = collections.defaultdict(list)
for st in rd("stop_times.txt"):
    hms = (st["arrival_time"] or st["departure_time"]).strip()
    try:
        h, m, sec = (int(x) for x in hms.split(":"))
        minute = h * 60 + m + sec / 60
    except ValueError:
        minute = None
    times[st["trip_id"]].append((int(st["stop_sequence"]), st["stop_id"], minute))

# A trip past midnight is sometimes written 23:58 → 00:05 instead of 24:05: keep its minutes growing
for tid, rows in times.items():
    rows.sort(key=lambda x: x[0])
    prev = None
    for i, (seq, sid, mi) in enumerate(rows):
        if mi is None:
            continue
        if prev is not None and mi < prev - 600:
            mi += 1440
            rows[i] = (seq, sid, mi)
        prev = mi

def dist(a, b):
    """metres between (lat, lon) points"""
    import math
    r = 6371000.0
    la1, lo1, la2, lo2 = map(math.radians, (a[0], a[1], b[0], b[1]))
    h = math.sin((la2 - la1) / 2) ** 2 + math.cos(la1) * math.cos(la2) * math.sin((lo2 - lo1) / 2) ** 2
    return 2 * r * math.asin(math.sqrt(h))


def interpolate(offsets, coords):
    """Fills stops without a scheduled time, splitting time between timed stops by distance."""
    n = len(offsets)
    if n == 0:
        return offsets
    cum = [0.0]
    for i in range(1, n):
        cum.append(cum[-1] + dist(coords[i - 1], coords[i]))
    known = [i for i, v in enumerate(offsets) if v is not None]
    if not known:
        return [None] * n
    out = list(offsets)
    for i in range(n):
        if out[i] is not None:
            continue
        before = max((k for k in known if k < i), default=None)
        after = min((k for k in known if k > i), default=None)
        if before is not None and after is not None:
            span = cum[after] - cum[before]
            f = (cum[i] - cum[before]) / span if span > 0 else 0.0
            out[i] = offsets[before] + f * (offsets[after] - offsets[before])
        elif before is not None:  # after the last timed stop: ~20 km/h
            out[i] = offsets[before] + (cum[i] - cum[before]) / 333.0
    return [round(v) if v is not None else None for v in out]


def clip(segs, shape, own_stops, limit=130):
    """The parts of [segs] within [limit] m of this way's own rough line; the rough line if stops would be left out."""
    import math
    lat0 = math.radians(own_stops[0][0])
    def xy(lon, lat):
        return lon * 111320 * math.cos(lat0), lat * 110540
    path = [xy(*p) for p in shape]
    def near(pt):
        x, y = xy(*pt)
        best = 1e9
        for (ax, ay), (bx, by) in zip(path, path[1:]):
            dx, dy = bx - ax, by - ay
            l2 = dx * dx + dy * dy
            t = 0 if l2 == 0 else max(0, min(1, ((x - ax) * dx + (y - ay) * dy) / l2))
            best = min(best, math.hypot(ax + t * dx - x, ay + t * dy - y))
        return best <= limit
    out = []
    for seg in segs:
        part = []
        for pt in seg:
            if near(pt):
                part.append(pt)
            else:
                if len(part) > 1:
                    out.append(part)
                part = []
        if len(part) > 1:
            out.append(part)
    # Past the first / last stop the line must not go on
    pts = [p for s in out for p in s]
    ok = pts and all(min(dist((la, lo), (p[1], p[0])) for p in pts) < 160 for la, lo in own_stops)
    return out if ok else [shape]


bundle = collections.defaultdict(list)
for rid, r in routes.items():
    short = r["route_short_name"].strip()
    by_dir = collections.defaultdict(list)
    for t in trips:
        if t["route_id"] == rid:
            by_dir[t["direction_id"]].append(t)
    for d in sorted(by_dir):
        ts = by_dir[d]
        # Trips grouped by the stops they serve: the most common group is the route, the others its variants
        # (line 6 to Duvanište / Skopska, line 13 to Trošarina / Delijski vis…)
        groups = collections.defaultdict(list)
        for t in ts:
            groups[tuple(sid for _, sid, _ in sorted(times[t["trip_id"]], key=lambda x: x[0]) if sid in stops)].append(t)
        ordered = sorted((g for g in groups.items() if len(g[0]) > 1), key=lambda g: -len(g[1]))

        def profile(t, seq):
            """Minutes from the first stop to each stop for one trip (the city gives every trip its own)."""
            rows = [(sid, mi) for _, sid, mi in sorted(times[t["trip_id"]], key=lambda x: x[0]) if sid in stops]
            start = next((mi for _, mi in rows if mi is not None), None)
            offs = [(mi - start) if (mi is not None and start is not None) else None for _, mi in rows]
            return start, tuple(interpolate(offs, [(float(st["stop_lat"]), float(st["stop_lon"])) for st in seq]))

        def describe(group):
            first = group[0]
            rows = [(sid, mi) for _, sid, mi in sorted(times[first["trip_id"]], key=lambda x: x[0]) if sid in stops]
            seq = [stops[sid] for sid, _ in rows]
            # Every trip's minutes; the most common ones are the usual (default) minutes
            per_trip = [(t, *profile(t, seq)) for t in group]
            common = collections.Counter(p for _, _, p in per_trip if None not in p).most_common()
            usual = common[0][0] if common else profile(first, seq)[1]
            rep = next((t for t, _, p in per_trip if p == usual), first)
            rows = [(sid, mi) for _, sid, mi in sorted(times[rep["trip_id"]], key=lambda x: x[0]) if sid in stops]
            shape_id = collections.Counter(t["shape_id"] for t in group).most_common(1)[0][0]
            # Trips that take other minutes: "service" → first-stop time "HH:mm" → which list of minutes
            profiles, timing = [], {}
            if len(common) > 1:
                profiles = [list(p) for p, _ in common]
                index = {p: i for i, (p, _) in enumerate(common)}
                for t, start, p in per_trip:
                    if start is None or p not in index:
                        continue
                    m = round(start) % 1440
                    timing.setdefault(t["service_id"], {})[f"{m // 60:02d}:{m % 60:02d}"] = index[p]
            return rep, rows, seq, list(usual), [[lon, lat] for _, lon, lat in sorted(shapes[shape_id])], profiles, timing

        def stop_list(seq, offsets):
            return [
                {"name": st["stop_name"], "lat": round(float(st["stop_lat"]), 6), "lon": round(float(st["stop_lon"]), 6),
                 "offset": off}
                for st, off in zip(seq, offsets)
            ]

        rep, rows, seq, offsets, pts, profiles, timing = describe(ordered[0][1])
        variants = []
        for _, group in ordered[1:]:
            v, _, vseq, voff, vpts, vprof, vtim = describe(group)
            variants.append({"name": v["trip_headsign"], "from": vseq[0]["stop_name"], "to": vseq[-1]["stop_name"],
                             "segments": [vpts], "stops": stop_list(vseq, voff),
                             **({"profiles": vprof, "timing": vtim} if vprof else {})})
        # Weekday departures from the first stop, for the two weekday modes the city runs:
        # "mtwtf" = school days (full), "mtwtf_summer" = school holidays (reduced)
        rep_off = {sid: off for (sid, _), off in zip(rows, offsets) if off is not None}
        def deps(service):
            out = set()
            for t in ts:
                if t["service_id"] != service:
                    continue
                st = sorted(times[t["trip_id"]], key=lambda x: x[0])
                first = next(((sid, mi) for _, sid, mi in st if mi is not None and sid in rep_off), None)
                if first is None:
                    continue
                m = round(first[1] - rep_off[first[0]])
                out.add(f"{m // 60:02d}:{m % 60:02d}")
            return sorted(out)
        school, holiday = deps("mtwtf"), deps("mtwtf_summer")
        # Line 34 is two loops in GTFS (34A / 34B) = directions A and B of line "34".
        line = short[:-1] if short in ("34A", "34B") else short
        bundle[line].append({
            "name": rep["trip_headsign"],
            "ref": short if line != short else "",
            "from": seq[0]["stop_name"] if seq else "",
            "to": seq[-1]["stop_name"] if seq else "",
            "segments": [pts],
            "school": school,
            "holiday": holiday,
            "stops": stop_list(seq, offsets),
            **({"profiles": profiles, "timing": timing} if profiles else {}),
            **({"variants": variants} if variants else {}),
        })
for k in bundle:
    bundle[k].sort(key=lambda x: x["ref"])

# Some GTFS shapes are rough (about stop-to-stop straight lines). The city's route GeoJSON
# draws those lines in more detail (both directions merged), so use it only for rough ones.
improved = set()
geo = json.load(open(geo_path, encoding="utf-8"))
for f in geo["features"]:
    name = f["properties"].get("route_name", "").strip()
    g = f["geometry"]
    segs = g["coordinates"] if g["type"] == "MultiLineString" else [g["coordinates"]]
    segs = [[[round(c[0], 6), round(c[1], 6)] for c in seg] for seg in segs if len(seg) >= 2]
    geo_pts = sum(len(x) for x in segs)
    line = name[:-1] if name in ("34A", "34B") else name
    for i, r in enumerate(bundle.get(line, [])):
        if line != name and r["ref"] != name:
            continue
        shape_pts = sum(len(x) for x in r["segments"])
        rough = shape_pts < 4 * max(len(r["stops"]), 1)
        if rough and geo_pts > 1.5 * shape_pts:
            # The drawing has every way of the line: keep the part this way runs
            for w in [r] + r.get("variants", []):
                own = [(s["lat"], s["lon"]) for s in w["stops"]]
                w["segments"] = clip(segs, w["segments"][0], own) if r.get("variants") else segs
            improved.add((line, i))

json.dump(
    {"source": "City of Niš GTFS (data.gov.rs), Serbian Open Data License", "lines": bundle},
    open(out, "w", encoding="utf-8"),
    ensure_ascii=False,
    separators=(",", ":"),
)

for k in sorted(bundle, key=lambda x: (int("".join(c for c in x if c.isdigit())), x)):
    print(k.ljust(4), " | ".join(
        f"{r['ref'] or '-'}: {r['from']} → {r['to']} ({len(r['stops'])} stops, "
        f"{sum(len(x) for x in r['segments'])} pts{' geojson' if (k, i) in improved else ''})"
        for i, r in enumerate(bundle[k])
    ))
