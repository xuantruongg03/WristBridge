// One bounded WMS viewport, in metres. EOX returns JPEG for this layer.
const prefix = 'https://tiles.maps.eox.at/wms?SERVICE=WMS&VERSION=1.1.1&REQUEST=GetMap' +
  '&LAYERS=s2cloudless-2025_3857,overlay_3857&STYLES=,&SRS=EPSG:3857' +
  '&FORMAT=image/jpeg&WIDTH=240&HEIGHT=240&BBOX='

export function mapURL(frame) {
  const {x,y,half} = frame
  return prefix + [x-half,y-half,x+half,y+half].join(',')
}

export function validURL(url) {
  if (typeof url!=='string' || url.indexOf(prefix)!==0) return false
  const bbox=url.slice(prefix.length)
  if (!/^-?\d{1,8}(,-?\d{1,8}){3}$/.test(bbox)) return false
  const [w,s,e,n]=bbox.split(',').map(Number)
  return Math.max(Math.abs(w),Math.abs(e),Math.abs(n),Math.abs(s))<=20037508 &&
    e-w===n-s && e-w>=128 && e-w<=100000
}
