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
  return { path: line.map(screen), pin: location && screen(location), remaining: length-progress, length, progress, deviation }
}

// Optional compact events. WB1 is retained for earlier phone builds.
export function readTrack(value) {
  const empty = { points: [], events: [] }
  if (typeof value !== 'string' || value.length > 2047) return empty
  if (value.slice(0,4) !== 'WB2.') return {points:decode(value),events:[]}
  const tokens = value.split('|')
  const points = decode('WB1'+tokens.shift().slice(3))
  if (!points.length) return empty
  const events = []
  let last = -1
  for (const token of tokens) {
    if (!/^[1-9][a-z0-9]{1,3}$/.test(token)) return empty
    const at = parseInt(token.slice(1),36)
    if (at < last || at > 10000) return empty
    events.push({at:at/10000,kind:Number(token[0])})
    last = at
  }
  return {points,events}
}

const labels = ['', 'Camera', 'Đèn đỏ', 'Đường sắt', 'Dừng', 'Gờ', 'Rẽ trái', 'Rẽ phải', 'Quay đầu', 'Vòng xuyến']
export function upcoming(events, map) {
  if (!map.pin || map.deviation > 25) return null
  for (const e of events) {
    const ahead = e.at*map.length-map.progress
    if (ahead > 350) return null
    if (ahead > 3) return {label:labels[e.kind], meters:Math.round(ahead)}
  }
  return null
}

// Estimated speed over a few fixes. Avoid reflecting a stale or implausible jump.
export function speed(previous, current) {
  if (!previous || !current) return null
  const dt = current.time-previous.time
  if (dt < 3000 || dt > 12000) return null
  const d = Math.hypot((current.p[0]-previous.p[0])*111195,
    (current.p[1]-previous.p[1])*111195*Math.cos(current.p[0]*Math.PI/180))
  const kmh = Math.round(d*3600/dt)
  return kmh > 240 ? null : d < 6 ? 0 : kmh
}

// Clip to a 103-pixel radius before drawing. No lines cross the status or guidance text.
export function focus(points, fix, radius, bearing=0) {
  const cos = Math.cos(fix[0]*Math.PI/180)
  const xy = p => [(p[1]-fix[1])*cos*111195, (fix[0]-p[0])*111195]
  const segments = []
  const a=bearing*Math.PI/180,c=Math.cos(a),s=Math.sin(a)
  const screen = (x,y) => [Math.round(227+(c*x+s*y)*103/radius),Math.round(203+(-s*x+c*y)*103/radius)]
  let [x,y] = xy(points[0])
  for(let i=1;i<points.length;i++) {
    const [bx,by] = xy(points[i])
    const dx=bx-x,dy=by-y,span=dx*dx+dy*dy
    if (span>0) {
      const t=-(x*dx+y*dy)/span
      const h2=radius*radius-(x+t*dx)*(x+t*dx)-(y+t*dy)*(y+t*dy)
      if (h2>=0) {
        const delta=Math.sqrt(h2/span)
        const a=Math.max(0,t-delta),b=Math.min(1,t+delta)
        if (b>a) segments.push([screen(x+a*dx,y+a*dy),screen(x+b*dx,y+b*dy)])
      }
    }
    x=bx; y=by
  }
  return {segments,finish: Math.hypot(x,y)<=radius ? screen(x,y) : null}
}

// Switch to a new course only with enough displacement to reject stationary jitter.
export function course(previous,current,held) {
  if (!previous || !current || current.time-previous.time>12000) return null
  const dt=current.time-previous.time
  if(dt<750)return held
  const east=(current.p[1]-previous.p[1])*Math.cos(current.p[0]*Math.PI/180)
  const north=current.p[0]-previous.p[0]
  const meters=Math.hypot(east,north)*111195
  if (meters<6 || meters*3600/dt>240) return held
  const sample=(Math.atan2(east,north)*180/Math.PI+360)%360
  if (held==null) return sample
  const change=(sample-held+540)%360-180
  if (Math.abs(change)<=4) return held
  return (held+(Math.abs(change)>30?change:change*0.5)+360)%360
}

export function radius(length,near,kmh,level) {
  const base=near ? 160 : kmh>45 ? 500 : Math.max(70,Math.min(290,length))
  return base/Math.pow(2,Math.max(-2,Math.min(2,level))*.5)
}
