"""Builds the offline speed-limit + speed-camera database for the launcher.

Source: OpenStreetMap (© OpenStreetMap contributors, ODbL 1.0), fetched with Overpass into raw/.
Output: carlauncher_roads.sqlite, which the app ships with (or downloads once):
  cameras(id, lat, lon, maxspeed, direction, exact, cell)  direction: travel heading when exact=1, else only the lens axis
  places(id, kind, lat, lon, name, name_en, cell)          kind: f = fuel station, m = mosque; name is null when unnamed
  segments(id, lat1, lon1, lat2, lon2, maxspeed, cell)    cell = grid index, 0.01° (~1.1 km)
Lookup on the device: take the GPS cell plus its 8 neighbours, find the nearest segment
whose direction matches the heading, and read its maxspeed. Cameras: the same cells, within ~1 km ahead.

Run:  python build_db.py
"""
import json, math, re, sqlite3, pathlib

HERE = pathlib.Path(__file__).parent
RAW = HERE / 'raw'
OUT = HERE / 'carlauncher_roads.sqlite'
CELL = 0.01

def cell_of(lat, lon):
    return int(math.floor(lat / CELL)) * 100000 + int(math.floor(lon / CELL))

def parse_speed(v):
    if not v:
        return None
    m = re.match(r'\s*(\d+)\s*(mph)?', str(v))
    if not m:
        return None
    s = int(m.group(1))
    return round(s * 1.609) if m.group(2) else s

def dist(la1, lo1, la2, lo2):
    return math.hypot((la1 - la2) * 111320, (lo1 - lo2) * 111320 * math.cos(math.radians(la1)))

def bearing(a, b):
    k = math.cos(math.radians(a['lat']))
    return round((math.degrees(math.atan2((b['lon'] - a['lon']) * k, b['lat'] - a['lat'])) + 360) % 360)

# names that only say "a station" / "a mosque": the app prints its own word for those
GENERIC = {'محطة وقود', 'وقود', 'محطة', 'محطة بنزين', 'بنزين', 'مسجد', 'المسجد', 'جامع', 'petrol station', 'gas station', 'fuel station', 'fuel', 'mosque', 'masjid', 'masjed'}

def main():
    if OUT.exists():
        OUT.unlink()
    db = sqlite3.connect(OUT)
    db.executescript("""
      CREATE TABLE cameras(id INTEGER PRIMARY KEY, lat REAL, lon REAL, maxspeed INTEGER, direction REAL, exact INTEGER, cell INTEGER);
      CREATE TABLE places(id INTEGER PRIMARY KEY, kind TEXT, lat REAL, lon REAL, name TEXT, name_en TEXT, cell INTEGER);
      CREATE TABLE segments(id INTEGER PRIMARY KEY, lat1 REAL, lon1 REAL, lat2 REAL, lon2 REAL, maxspeed INTEGER, cell INTEGER);
      CREATE TABLE meta(k TEXT PRIMARY KEY, v TEXT);
    """)

    cams = json.load(open(RAW / 'cameras_osm.json', encoding='utf-8'))['elements']
    nodes = {e['id']: e for e in cams if e['type'] == 'node'}
    # Enforcement relations: from -> device -> to, only tens of metres apart. They describe ONE ordinary camera
    # (not average speed) and give its limit plus the travel direction it watches.
    rel = {}
    for e in cams:
        if e['type'] == 'relation' and e.get('tags', {}).get('enforcement') == 'maxspeed':
            m = {x['role']: nodes.get(x['ref']) for x in e.get('members', []) if x['type'] == 'node'}
            if m.get('device'):
                head = bearing(m['from'], m['to']) if m.get('from') and m.get('to') else None
                rel[m['device']['id']] = (parse_speed(e['tags'].get('maxspeed')), head)
    rows = []
    for nid, e in nodes.items():
        t = e.get('tags') or {}
        if t.get('highway') != 'speed_camera' and nid not in rel:
            continue
        lim, head = rel.get(nid, (None, None))
        lim = lim or parse_speed(t.get('maxspeed'))
        # exact = travel direction. Otherwise OSM's "direction" is where the lens points: most Saudi ones face the
        # oncoming traffic, some follow it, so the app may only use it as an axis.
        try: facing = float(t.get('direction', ''))
        except ValueError: facing = None
        rows.append((nid, e['lat'], e['lon'], lim, head if head is not None else facing, 1 if head is not None else 0))
    # the same camera mapped twice within 25 m: keep the one that knows more
    rows.sort(key=lambda r: -((r[3] is not None) + (r[4] is not None) + r[5]))
    kept = []
    for r in rows:
        if any(dist(r[1], r[2], k[1], k[2]) < 25 and (r[4] is None or not (r[5] and k[5]) or abs((r[4] - k[4] + 180) % 360 - 180) < 60) for k in kept):
            continue
        kept.append(r)
        db.execute('INSERT INTO cameras VALUES(?,?,?,?,?,?,?)', (*r, cell_of(r[1], r[2])))
    n_cam = len(kept)

    n_pl = {'fuel': 0, 'mosque': 0}
    pid = 0
    for kind in n_pl:
        for e in json.load(open(RAW / f'{kind}_osm.json', encoding='utf-8'))['elements']:
            t = e.get('tags') or {}
            c = e.get('center') or e
            names = [t.get(k) for k in ('name:ar', 'name', 'brand:ar', 'brand', 'name:en', 'brand:en')]
            ar = next((n for n in names if n and re.search('[\u0600-\u06ff]', n)), None)
            en = next((n for n in (t.get('name:en'), t.get('brand:en'), t.get('name'), t.get('brand')) if n and not re.search('[\u0600-\u06ff]', n)), None)
            if 'مغلق' in (ar or '') or t.get('disused') == 'yes' or t.get('abandoned') == 'yes':
                continue
            if ar in GENERIC: ar = None
            if en and en.lower() in GENERIC: en = None
            pid += 1; n_pl[kind] += 1
            db.execute('INSERT INTO places VALUES(?,?,?,?,?,?,?)', (pid, kind[0], round(c['lat'], 6), round(c['lon'], 6), ar or en, en or ar, cell_of(c['lat'], c['lon'])))
    db.execute('CREATE INDEX place_lat ON places(kind, lat)')

    n_seg = n_way = 0
    p = RAW / 'maxspeed_osm.json'
    if p.exists():
        ways = json.load(open(p, encoding='utf-8'))['elements']
        sid = 0
        for w in ways:
            sp = parse_speed((w.get('tags') or {}).get('maxspeed'))
            g = w.get('geometry') or []
            if not sp or len(g) < 2:
                continue
            n_way += 1
            for a, b in zip(g, g[1:]):
                sid += 1
                c = cell_of((a['lat'] + b['lat']) / 2, (a['lon'] + b['lon']) / 2)
                db.execute('INSERT INTO segments VALUES(?,?,?,?,?,?,?)', (sid, round(a['lat'], 6), round(a['lon'], 6),
                           round(b['lat'], 6), round(b['lon'], 6), sp, c))
                n_seg += 1
    db.execute('CREATE INDEX seg_cell ON segments(cell)')
    db.execute('CREATE INDEX cam_cell ON cameras(cell)')
    db.executemany('INSERT INTO meta VALUES(?,?)', [('source', 'OpenStreetMap contributors, ODbL 1.0'),
                   ('cell_deg', str(CELL)), ('cameras', str(n_cam)), ('fuel', str(n_pl['fuel'])), ('mosques', str(n_pl['mosque'])), ('ways', str(n_way)), ('segments', str(n_seg))])
    db.commit()
    db.execute('VACUUM')
    db.close()
    print(f'cameras={n_cam} places={n_pl} ways={n_way} segments={n_seg} size={OUT.stat().st_size/1e6:.1f} MB')

if __name__ == '__main__':
    main()
