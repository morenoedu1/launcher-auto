sudo apt-get update -q >/dev/null; sudo apt-get install -yq osmium-tool >/dev/null
curl -fsSL -o ar.pbf https://download.geofabrik.de/south-america/argentina-latest.osm.pbf
osmium tags-filter ar.pbf w/building -o b.pbf
echo "RES edificios AR $(osmium fileinfo -e -g data.count.ways b.pbf) $(stat -c %s b.pbf)"
osmium extract -b -62.02,-33.79,-61.92,-33.70 ar.pbf -o v.pbf
osmium tags-count v.pbf building highway leisure landuse natural oneway=yes | head -60 | sed 's/^/RES /'
curl -fsSL -o l.csv https://minedbuildings.z5.web.core.windows.net/global-buildings/dataset-links.csv
grep '^Argentina' l.csv | wc -l | sed 's/^/RES filas /'
grep '^Argentina' l.csv | awk -F, '{print $4}' | sed 's/GB/ 1e9/;s/MB/ 1e6/;s/KB/ 1e3/;s/B$/ 1/' | awk '{s+=$1*$2} END {print "RES bytes MS", s}'
cat > q.py <<'P'
import math,gzip,json,urllib.request
z=9;la,lo=-33.7456,-61.9688;n=2**z
x=int((lo+180)/360*n);y=int((1-math.asinh(math.tan(math.radians(la)))/math.pi)/2*n)
q=''.join(str((x>>i&1)+2*(y>>i&1)) for i in range(z-1,-1,-1));print('RES q',q)
for l in open('l.csv'):
    f=l.strip().split(',')
    if f[0]=='Argentina' and f[1] in(q,q.lstrip('0')):
        d=gzip.decompress(urllib.request.urlopen(f[2]).read()).decode().splitlines()
        c=0
        for r in d:
            p=json.loads(r)['geometry']['coordinates'][0][0];c+=-62.02<p[0]<-61.92 and -33.79<p[1]<-33.70
        print('RES',l.strip(),len(d),'en VT',c);print('RES',d[0][:400])
P
python3 q.py
