"""Build the offline road index. pip install osmium==4.4.0
python tools/roads.py vietnam-latest.osm.pbf app/src/main/assets/roads.pack
Data © OpenStreetMap contributors, ODbL 1.0. Source https://download.geofabrik.de/asia/vietnam.html
"""
import collections
import gzip
import math
import re
import struct
import sys

import osmium as osm


def speed(s):
    m = re.fullmatch(r'(\d{1,3})(?: ?km/h)?', s or '')
    return int(m[1]) if m and 5 <= int(m[1]) <= 200 else 0


def point(loc):
    return round(loc.lat * 100000), round(loc.lon * 100000)


def build(source, output):
    # Per-vehicle and directional restrictions win. Avoid time-dependent limits.
    def limit(tags, mode, direction):
        if any('conditional' in tag.k and 'maxspeed' in tag.k for tag in tags):
            return 0
        for suffix in [f':{mode}:{direction}', f':{mode}', f':{direction}', '']:
            value = tags.get('maxspeed' + suffix)
            if value is not None:
                return speed(value)
        return 0

    marks = {}
    totals = collections.Counter()
    enforcement = {'maxspeed': 1, 'traffic_signals': 2, 'redlight': 2, 'red_light': 2}
    for n in osm.FileProcessor(source, osm.osm.NODE).with_filter(osm.filter.TagFilter(
            ('highway', 'speed_camera'), ('highway', 'stop'), ('railway', 'level_crossing'),
            ('traffic_calming', 'bump'), ('traffic_calming', 'hump'), ('enforcement', 'traffic_signals'),
            ('enforcement', 'redlight'), ('enforcement', 'maxspeed'))):
        kind = enforcement.get(n.tags.get('enforcement'))
        if not kind:
            if n.tags.get('highway') == 'speed_camera':
                kind = 1
            elif n.tags.get('railway') == 'level_crossing':
                kind = 3
            elif n.tags.get('highway') == 'stop':
                kind = 4
            else:
                kind = 5
        direction = n.tags.get('direction', '')
        marks[point(n.location)] = kind, int(direction) % 360 if re.fullmatch(r'\d{1,3}', direction) else -1

    relations = []
    for rel in osm.FileProcessor(source, osm.osm.RELATION).with_filter(osm.filter.KeyFilter('enforcement')):
        kind = enforcement.get(rel.tags.get('enforcement'))
        if kind:
            nodes = {m.role: m.ref for m in rel.members if m.type == 'n'}
            if 'device' in nodes or 'from' in nodes:
                relations.append((kind, nodes))

    fp = osm.FileProcessor(source, osm.osm.NODE | osm.osm.WAY).with_locations('flex_mem')
    fp.with_filter(osm.filter.EntityFilter(osm.osm.WAY))
    fp.with_filter(osm.filter.KeyFilter('maxspeed','maxspeed:motorcycle','maxspeed:motorcar',
                                        'maxspeed:forward','maxspeed:backward'))
    with open(output, 'wb') as out, gzip.GzipFile(filename='', mode='wb', fileobj=out, mtime=0) as f:
        f.write(b'WB18')
        for way in fp:
            tags = way.tags
            if not tags.get('highway') or tags.get('highway') in ('construction', 'proposed','footway','cycleway','path'):
                continue
            limits = [limit(tags, mode, d) for mode in ('motorcar','motorcycle') for d in ('forward','backward')]
            if tags.get('oneway') in ('yes','true','1'):
                limits[1] = limits[3] = 0
            if tags.get('oneway') == '-1':
                limits[0] = limits[2] = 0
            if tags.get('highway') in ('motorway','motorway_link') or tags.get('motorcycle') == 'no':
                limits[2] = limits[3] = 0
            if not any(limits):
                continue
            last = None
            for node in way.nodes:
                here = point(node.location) if node.location.valid() else None
                if here and last and last != here:
                    f.write(struct.pack('>BiiiiBBBB',0,*last,*here,*limits))
                    totals['segments'] += 1
                last = here
        for kind,nodes in relations:
            try:
                loc = lambda role: point(fp.node_location_storage.get(nodes[role]))
                at = loc('from' if 'from' in nodes else 'device')
                direction = -1
                if 'to' in nodes:
                    end = loc('to')
                    direction = round(math.degrees(math.atan2(end[1]-at[1], end[0]-at[0]))) % 360
                marks[at] = kind,direction
            except (KeyError, osm.InvalidLocationError):
                pass
        for coord, (kind, direction) in sorted(marks.items()):
            f.write(struct.pack('>Biih',kind,*coord,direction))
            totals[kind] += 1
    print(totals)


if __name__ == '__main__':
    build(*sys.argv[1:])
