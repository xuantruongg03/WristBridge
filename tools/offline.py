"""Build the downloadable, versioned road graph. Requires osmium 4.4.0.
Run from the repository root: python tools/offline.py vietnam-latest.osm.pbf
Source: https://download.geofabrik.de/asia/vietnam.html © OpenStreetMap contributors, ODbL 1.0.
"""
import collections, gzip, hashlib, struct, sys
from pathlib import Path
import osmium as osm

roads = 'motorway trunk primary secondary tertiary residential unclassified living_street service track road'.split()
denied = {'private','no','agricultural','forestry','military','customers','delivery','destination','emergency'}
bad = {'gravel','fine_gravel','ground','dirt','sand','unpaved','earth','mud','grass','pebblestone','compacted','rock'}
def access(t,kind,mode):
    v=next((t[k] for k in (mode,'motor_vehicle','vehicle','access') if k in t),None)
    if v in denied or (mode=='motorcycle' and (kind=='motorway' or t.get('motorroad')=='yes')): return 0
    if kind=='track' and v not in ('yes','permissive','designated'): return 0
    if t.get('service') in ('driveway','emergency_access','parking_aisle') and not v:return 0
    d=t.get('oneway:'+mode,t.get('oneway','yes' if kind=='motorway' or t.get('junction')=='roundabout' else 'no'))
    flag=1 if d in ('yes','1','true') else 2 if d in ('-1','reverse') else 3
    for i,side in enumerate(('forward','backward')):
        if any(t.get(k+':'+side) in denied for k in (mode,'motor_vehicle','vehicle','access')):flag &= ~(1<<i)
    return flag

def cell(x,y):
    return (x//5000)*10000+y//5000

def order(id):
    a,b=divmod(id,10000)
    return sum(((a>>i&1)+2*(b>>i&1))<<(2*i) for i in range(13))

def build(source):
    data=collections.defaultdict(bytearray)
    ids={}
    blocks={}
    # Via-node turn restrictions and blocked nodes retain OSM topology even on bridges.
    for n in osm.FileProcessor(source,osm.osm.NODE).with_filter(osm.filter.KeyFilter('barrier','highway','access')):
        t=dict(n.tags)
        if t.get('barrier') in ('bollard','block','cycle_barrier','bus_trap','jersey_barrier') or t.get('access') in denied or t.get('motor_vehicle')=='no':
            blocks[n.id]=(1 if t.get('motorcar')!='yes' else 0)|(2 if t.get('motorcycle')!='yes' else 0)
    fp=osm.FileProcessor(source,osm.osm.NODE|osm.osm.WAY).with_locations('flex_mem')
    fp.with_filter(osm.filter.EntityFilter(osm.osm.WAY)).with_filter(osm.filter.KeyFilter('highway'))
    count=0
    for w in fp:
        t=dict(w.tags)
        kind=t['highway'].removesuffix('_link')
        if kind not in roads or 'construction' in t:continue
        flags=access(t,kind,'motorcar') | (access(t,kind,'motorcycle')<<2)
        if not flags:continue
        if t.get('toll')=='yes':flags|=16
        if t.get('surface') in bad or kind=='track' or t.get('smoothness') in ('bad','very_bad','horrible','impassable'):flags|=32
        if t.get('junction')=='roundabout':flags|=64
        if t.get('highway').endswith('_link'):flags|=128
        name=(t.get('name:vi') or t.get('name') or t.get('ref') or '')[:80].encode('utf8')
        prev=None
        for n in w.nodes:
            if not n.location.valid():prev=None;continue
            ref=n.ref
            seq=ids.setdefault(ref,len(ids)+1)
            x=round(n.location.lat*100000);y=round(n.location.lon*100000)
            pt=(seq,x,y)
            if prev and prev[0]!=seq:
                tile=cell((x+prev[1])//2,(y+prev[2])//2)
                bits=flags
                gates=blocks.get(ref,0)|prev_gate
                if gates&1:bits &= ~3
                if gates&2:bits &= ~12
                if bits&15:
                    # Fixed width, one block per edge. gzip compresses repeated names and endpoints.
                    data[tile]+=struct.pack('>IBBB',w.id,bits,roads.index(kind),len(name))+name+struct.pack('>IIIIII',*prev,*pt)
                    count+=1
            prev=pt;prev_gate=blocks.get(ref,0)
        if count and count%400000<2: print('edges',count,flush=True)
    print('edges',count,'nodes',len(ids),'cells',len(data),flush=True)
    rules=collections.defaultdict(bytearray)
    for rel in osm.FileProcessor(source,osm.osm.RELATION).with_filter(osm.filter.TagFilter(('type','restriction'))):
        m={e.role:e for e in rel.members}
        if not all(i in m for i in ('via','from','to')) or m['via'].type!='n':continue
        via=m['via'].ref
        if via not in ids:continue
        p=fp.node_location_storage.get(via)
        tile=cell(round(p.lat*1e5),round(p.lon*1e5))
        for vehicle,mask in [('motorcar',1),('motorcycle',2)]:
            tag=rel.tags.get('restriction:'+vehicle,rel.tags.get('restriction',''))
            if vehicle in rel.tags.get('except','') or not tag.startswith(('no_','only_')):continue
            rules[tile]+=struct.pack('>IIIB',ids[via],m['from'].ref,m['to'].ref,mask|(4 if tag.startswith('only_') else 0)|(8 if tag=='no_u_turn' else 0))
    print('rules',sum(map(len,rules.values()))//13,flush=True)
    folder=Path('offline/v1'); folder.mkdir(parents=True,exist_ok=True)
    idx=Path('app/src/main/assets/vn-index.txt')
    part=bytearray(); rows=[];entries=[]
    def flush():
        if not part:return
        name=hashlib.sha256(part).hexdigest()
        (folder/(name[:16]+'.wbr')).write_bytes(part)
        entries.append(name+' '+str(len(part))+' '+' '.join(rows))
        rows.clear();part.clear()
    for tile in sorted(data,key=order):
        buf=gzip.compress(struct.pack('>I',len(rules[tile])//13)+rules[tile]+data[tile],compresslevel=6,mtime=0)
        if len(part)+len(buf)>2000000:flush()
        rows.append(str(tile)+':'+str(len(buf)))
        part.extend(buf)
    flush()
    idx.write_text('\n'.join(entries)+'\n')
    print('packs',len(entries),flush=True)

if __name__=='__main__':build(sys.argv[1])
