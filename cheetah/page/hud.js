import {fmt} from './track.js'

export const sea=0x081820,mint=0x69f4cd,white=0xffffff,gold=0xffdc44
const dark=0x03090e
const round=Math.round
function rect(c,x,y,w,h,color) {
  // The API 3.0 documentation and device-types use different field names.
  c.drawRect({x,y,w,h,x1:x,y1:y,x2:x+w-1,y2:y+h-1,color})
}
export function disk(c,x,y,r,color) {
  c.drawCircle({center_x:x,center_y:y,radius:r,color})
}
function line(c,p,q,color,width) {
  c.drawLine({x1:p[0],y1:p[1],x2:q[0],y2:q[1],color,line_width:width})
}
function stroke(c,color,width) {
  c.setPaint({color,line_width:width})
}

export function route(c,segments){
  for (const [color,width] of [[0x071935,14],[0x378aff,8]]){
    stroke(c,color,width)
    for(const [a,b] of segments)line(c,a,b,color,width)
  }
}

export function pointer(c,bearing,top) {
  if(bearing==null){
    disk(c,227,227,13,white)
    disk(c,227,227,9,0x2179f6)
    return
  }
  const a=(bearing-top)*Math.PI/180
  const p=(x,y)=>[round(227+x*Math.cos(a)+y*Math.sin(a)),round(227+x*Math.sin(a)-y*Math.cos(a))]
  const tip=p(0,21),tail=p(0,-6)
  for(const [color,w] of [[0x113775,11],[white,6]]){
    stroke(c,color,w)
    for(const side of [-15,15]){
      line(c,p(side,-14),tip,color,w)
      line(c,p(side,-14),tail,color,w)
    }
  }
  stroke(c,white,8)
  line(c,tail,p(0,12),white,8)
}

// Icons are relative to the rider. Only the geographic layer rotates.
export function maneuver(c,kind,x,y,s,color){
  const w=round(9*s)
  const flip=kind===6 || kind===10 ? -1:1
  const point=(u,v)=>[round(x+flip*u*s),round(y+v*s)]
  function path(...pts){
    for(let i=1;i<pts.length;i++){
      const a=point(...pts[i-1]),b=point(...pts[i])
      line(c,a,b,color,w)
      disk(c,a[0],a[1],round(w/2),color)
      disk(c,b[0],b[1],round(w/2),color)
    }
  }
  stroke(c,color,w)
  if(kind===9){
    const circle=[]
    for(let i=0;i<=20;i++){
      const a=i*2*Math.PI/24
      circle.push([Math.sin(a)*18,Math.cos(a)*18+4])
    }
    path([0,32],...circle)
    path([0,-14],[0,-31])
    path([-12,-20],[0,-31],[12,-20])
    path([-27,4],[-18,4])
    path([18,4],[27,4])
  }else if(kind===8){
    path([20,28],[20,-12],[14,-23],[3,-27],[-10,-25],[-18,-16],[-18,12])
    path([-30,0],[-18,12],[-6,0])
  }else if(kind===10 || kind===11){
    path([-19,27],[-19,11],[20,-25])
    path([0,-25],[20,-25],[20,-5])
  }else if(kind===6 || kind===7){
    path([-20,28],[-20,-5],[-16,-13],[-8,-17],[24,-17])
    path([10,-31],[24,-17],[10,-3])
  }else if(kind===12){
    path([-15,28],[-15,-28],[22,-20],[-15,0])
  }else{
    path([0,28],[0,-26])
    path([-15,-11],[0,-26],[15,-11])
  }
}

export function panel(c,cue,kmh) {
  rect(c,0,252,454,202,dark)
  rect(c,194,252,66,4,mint)
  disk(c,88,310,48,0x142b35)
  maneuver(c,cue.kind,88,310,1.03,gold)
  if(cue.after)maneuver(c,cue.after,362,321,.54,white)
  if(kmh!=null){
    disk(c,62,174,34,0x547079)
    disk(c,62,174,32,0x0b1e29)
  }
  if(cue.hazard)rect(c,107,68,240,34,0xffca50)
}

export function strings(cue) {
  const distance=fmt(cue.meters)
  const road=cue.road||''
  return {
    distance,size:distance.length<=5?55:distance.length===6?48:distance.length===7?41:33,
    road:road.length>22?road.slice(0,20)+'…':road,
    roadSize:road.length>16?19:22,
    warning:cue.hazard?cue.hazard.label+' · '+cue.hazard.meters+' m':''
  }
}
