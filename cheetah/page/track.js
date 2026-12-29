import {mercator,viewport} from './satellite.js'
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
  let bend = Infinity
  if(location && deviation<=25) {
    let dist=0, initial=null
    for(let i=1;i<line.length;i++){
      const x=line[i][0]-line[i-1][0],y=line[i][1]-line[i-1][1]
      const span=Math.hypot(x,y)
      if(dist>progress+140)break
      if(span>0 && dist+span>progress) {
        if(initial===null)initial=[x/span,y/span]
        else if((initial[0]*x+initial[1]*y)/span<.848){bend=dist-progress;break}
      }
      dist+=span
    }
  }
  return { bend, path: line.map(screen), pin: location && screen(location), remaining: length-progress, length, progress, deviation }
}

// WB3 adds estimated minutes, exit numbers, slight turns and bounded road names.
export function readTrack(value) {
  const empty={points:[],events:[],minutes:0}
  if(typeof value!=='string'||value.length>2047)return empty
  const scaled=value.slice(0,4)==='WB4.'
  const detailed=scaled || value.slice(0,4)==='WB3.'
  if(!detailed && value.slice(0,4)!=='WB2.')return {points:decode(value),events:[],minutes:0}
  const tokens=value.split('|')
  const meta=tokens.shift().split('!')
  if(meta.length!==(scaled?3:detailed?2:1))return empty
  if(detailed && (!/^\d{1,4}$/.test(meta[1]) || Number(meta[1])>5999))return empty
  if(scaled && !/^(?:0|-?[12])$/.test(meta[2]))return empty
  const points=decode('WB1'+meta[0].slice(3))
  if(!points.length)return empty
  const events=[]
  let last=-1
  for(const token of tokens){
    const m=/^([1-9lr])([a-z0-9]{1,3})(?:\.([1-9][0-9]?))?(?::([^|:!\x00-\x1f]{1,50}))?$/.exec(token)
    if(!m || (!detailed && (m[3]||m[4]||!Number(m[1]))))return empty
    const at=parseInt(m[2],36)
    const kind=m[1]==='l'?10:m[1]==='r'?11:Number(m[1])
    if(at<last || at>10000 || (m[3] && kind!==9) || (m[4] && kind<6))return empty
    const e={at:at/10000,kind}
    if(m[3])e.exit=Number(m[3])
    if(m[4])e.road=m[4]
    events.push(e)
    last=at
  }
  return {points,events,minutes:Number(meta[1])||0,level:scaled?Number(meta[2]):0}
}

const labels=['','Camera','Đèn đỏ','Đường sắt','Dừng','Gờ','Rẽ trái','Rẽ phải','Quay đầu','Vòng xuyến','Chếch trái','Chếch phải']
export const fmt=m=>m<999.5?Math.round(m)+' m':(m/1000).toFixed(1).replace('.',',')+' km'

export function guide(events,map,minutes) {
  const left=Math.max(0,map.remaining)
  const eta=minutes && map.length ? Math.ceil(minutes*left/map.length) : 0
  const time=eta ? (eta<60?eta+' phút':Math.floor(eta/60)+'h'+('0'+eta%60).slice(-2)) : ''
  const total=fmt(left)+(time?' · '+time:'')
  const fallback={kind:0,title:'Theo tuyến',meters:left,road:'Còn lại',total:''}
  if(!map.pin || map.deviation>25)return fallback
  let turn=null,hazard=null,after=null
  for(const e of events) {
    const ahead=e.at*map.length-map.progress
    if(ahead<=3)continue
    if(e.kind<6){
      if(!hazard && ahead<=350)hazard={label:labels[e.kind],meters:Math.round(ahead)}
    }else if(!turn)turn={...e,meters:Math.round(ahead)}
    else if(!after && ahead-turn.meters<=400)after=e.kind
    if(turn && ahead>Math.max(350,turn.meters+400))break
  }
  if(left<=8)return {...fallback,kind:12,title:'Đến đích',road:'',meters:0}
  if(!turn)return {...fallback,hazard,kind:12,title:'Còn lại',road:'',total:time}
  return {...turn,after,hazard,total,road:turn.road||'',
    title:turn.exit?'Lối ra '+turn.exit:labels[turn.kind]}
}

// Keep the older 350 m event API for existing WB2 consumers.
export function upcoming(events,map) {
  if(!map.pin || map.deviation>25)return null
  for(const e of events){
    const ahead=e.at*map.length-map.progress
    if(ahead>350)return null
    if(ahead>3)return {label:labels[e.kind],meters:Math.round(ahead)}
  }
  return null
}

export function previewPoint(points,meters){
  for(let i=1;i<points.length;i++){
    const a=points[i-1],b=points[i]
    const d=111195*Math.hypot(b[0]-a[0],(b[1]-a[1])*Math.cos(a[0]*Math.PI/180))
    if(d>0 && meters<d) return [a[0]+(b[0]-a[0])*meters/d,a[1]+(b[1]-a[1])*meters/d]
    meters-=d
  }
  return points[points.length-1]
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

// Clip in the same projected plane used by the WMS image.
export function focus(points,fix,radius,bearing=0,clip=103) {
  const view=viewport(fix,radius,bearing)
  const xy=p=>{
    const [x,y]=view.point(...mercator(p))
    return [x-227,y-227]
  }
  const segments=[]
  const screen=(x,y)=>[Math.round(227+x),Math.round(227+y)]
  let [x,y] = xy(points[0])
  for(let i=1;i<points.length;i++) {
    const [bx,by] = xy(points[i])
    const dx=bx-x,dy=by-y,span=dx*dx+dy*dy
    if (span>0) {
      const t=-(x*dx+y*dy)/span
      const h2=clip*clip-(x+t*dx)*(x+t*dx)-(y+t*dy)*(y+t*dy)
      if (h2>=0) {
        const delta=Math.sqrt(h2/span)
        const a=Math.max(0,t-delta),b=Math.min(1,t+delta)
        if (b>a) segments.push([screen(x+a*dx,y+a*dy),screen(x+b*dx,y+b*dy)])
      }
    }
    x=bx; y=by
  }
  return {segments,finish: Math.hypot(x,y)<=clip ? screen(x,y) : null}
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

// Radius in metres per 103 dial pixels. Keep the outgoing arm on screen
// and avoid rescaling every GPS sample while the image is in flight.
export function radius(length,meters,kmh,level) {
  const cruise=kmh>45?175:118
  const base=meters<=60?65:meters<=125?103:cruise
  return Math.max(36,Math.min(base,Math.max(65,length))/Math.pow(2,Math.max(-2,Math.min(2,level))*.5))
}
