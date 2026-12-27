// Decode only the route copied locally. Never execute settings content or fetch a URL.
export function decode(value) {
  if (typeof value !== 'string' || value.length > 2047) return []
  const fields = value.split('.')
  if (fields.shift() !== 'WB1' || fields.length % 2 || fields.length < 4 || fields.length > 224) return []
  let lat = 0, lon = 0
  const points = []
  for (let i = 0; i < fields.length; i += 2) {
    if (!/^-?[a-z0-9]{1,5}$/.test(fields[i]) || !/^-?[a-z0-9]{1,5}$/.test(fields[i+1])) return []
    lat += parseInt(fields[i], 36)
    lon += parseInt(fields[i+1], 36)
    if (Math.abs(lat) > 9000000 || Math.abs(lon) > 18000000) return []
    points.push([lat / 1e5, lon / 1e5])
  }
  return points
}

// A Euclidean circle encloses the full path even on the diagonals.
// Labels occupy caps above y=87 and below y=367 on the 454 px face.
export function project(points, fix) {
  const [lat, lon] = points[0]
  const east = 111195 * Math.cos(lat * Math.PI / 180)
  const xy = p => [(p[1]-lon)*east, (lat-p[0])*111195]
  const line = points.map(xy)
  const location = fix && xy(fix)
  const all = location ? line.concat([location]) : line
  let top = 0, bottom = 0, left = 0, right = 0
  for (const [x,y] of all) {
    top = Math.min(top, y); bottom = Math.max(bottom, y)
    left = Math.min(left, x); right = Math.max(right, x)
  }
  const cx = (left+right)/2, cy = (top+bottom)/2
  const scale = Math.min(378/Math.max(1, right-left), 254/Math.max(1, bottom-top),
    402/Math.max(1, Math.hypot(right-left, bottom-top)))
  const screen = ([x,y]) => [Math.round(227+(x-cx)*scale),Math.round(227+(y-cy)*scale)]
  let length = 0, deviation = Infinity, progress = 0
  for (let i = 1; i < line.length; i++) {
    const [x,y] = line[i-1]
    const dx = line[i][0]-x, dy = line[i][1]-y
    const span = Math.hypot(dx,dy)
    if (location && span) {
      const u = location[0]-x, v = location[1]-y
      const t = Math.max(0, Math.min(1, (u*dx+v*dy)/(span*span)))
      const distance = Math.hypot(u-t*dx,v-t*dy)
      if (distance < deviation) { deviation = distance; progress = length+t*span }
    }
    length += span
  }
  return { path: line.map(screen), pin: location && screen(location), remaining: length-progress, deviation }
}
