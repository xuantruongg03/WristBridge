// Fixed WMS layers only. The transparent street PNG sits on the dark watch canvas.
const wms='https://tiles.maps.eox.at/wms?SERVICE=WMS&VERSION=1.1.1&REQUEST=GetMap&LAYERS='
const box='&WIDTH=240&HEIGHT=240&BBOX='
function prefix(mode) {
  if (mode==='day') return wms+'osm_3857&STYLES=&SRS=EPSG:3857&FORMAT=image/jpeg'+box
  if (mode==='night') return wms+'streets_3857&STYLES=&SRS=EPSG:3857&FORMAT=image/png'+box
  if (mode==='satellite') return wms+'s2cloudless-2025_3857,overlay_3857&STYLES=,&SRS=EPSG:3857&FORMAT=image/jpeg'+box
  return ''
}

export function mapMode(settings) {
  const mode=settings.getItem('basemap')
  if (mode==='night' || mode==='day' || mode==='none' || mode==='satellite')return mode
  return settings.getItem('satellite')==='1'?'satellite':'none'
}

export function mapURL(frame, mode='satellite') {
  const {x,y,half} = frame
  return prefix(mode) + [x-half,y-half,x+half,y+half].join(',')
}

export function validURL(url, mode='satellite') {
  const start=prefix(mode)
  if (!start || typeof url!=='string' || url.indexOf(start)!==0) return false
  const bbox=url.slice(start.length)
  if (!/^-?\d{1,8}(,-?\d{1,8}){3}$/.test(bbox)) return false
  const [w,s,e,n]=bbox.split(',').map(Number)
  return Math.max(Math.abs(w),Math.abs(e),Math.abs(n),Math.abs(s))<=20037508 &&
    e-w===n-s && e-w>=128 && e-w<=100000
}
