"""Builds the offline speed-limit + speed-camera database for the launcher.

Source: OpenStreetMap (© OpenStreetMap contributors, ODbL 1.0), fetched with Overpass into raw/.
Output: carlauncher_roads.sqlite, which the app ships with (or downloads once):
  cameras(id, lat, lon, maxspeed, direction, kind)        kind: fixed | average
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

def main():
    if OUT.exists():
        OUT.unlink()
    db = sqlite3.connect(OUT)
    db.executescript("""
      CREATE TABLE cameras(id INTEGER PRIMARY KEY, lat REAL, lon REAL, maxspeed INTEGER, direction TEXT, kind TEXT, cell INTEGER);
      CREATE TABLE segments(id INTEGER PRIMARY KEY, lat1 REAL, lon1 REAL, lat2 REAL, lon2 REAL, maxspeed INTEGER, cell INTEGER);
      CREATE TABLE meta(k TEXT PRIMARY KEY, v TEXT);
    """)

    cams = json.load(open(RAW / 'cameras_osm.json', encoding='utf-8'))['elements']
    nodes = {e['id']: e for e in cams if e['type'] == 'node'}
    avg_members = set()
    for e in cams:
        if e['type'] == 'relation' and e.get('tags', {}).get('enforcement') == 'maxspeed':
            for m in e.get('members', []):
                if m['type'] == 'node' and m.get('role') in ('device', 'from', 'to'):
                    avg_members.add(m['ref'])
    n_cam = 0
    for nid, e in nodes.items():
        t = e.get('tags') or {}
        if t.get('highway') != 'speed_camera' and nid not in avg_members:
            continue
        kind = 'average' if nid in avg_members or t.get('enforcement') == 'average_speed' else 'fixed'
        db.execute('INSERT INTO cameras VALUES(?,?,?,?,?,?,?)', (nid, e['lat'], e['lon'], parse_speed(t.get('maxspeed')),
                   t.get('direction'), kind, cell_of(e['lat'], e['lon'])))
        n_cam += 1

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
                   ('cell_deg', str(CELL)), ('cameras', str(n_cam)), ('ways', str(n_way)), ('segments', str(n_seg))])
    db.commit()
    db.execute('VACUUM')
    db.close()
    print(f'cameras={n_cam} ways={n_way} segments={n_seg} size={OUT.stat().st_size/1e6:.1f} MB')

if __name__ == '__main__':
    main()
