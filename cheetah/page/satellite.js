import { mapURL, validURL } from '../shared/earth.js'

const rad=Math.PI/180, R=6378137
export function mercator(p) {
  const y=Math.max(-85.05112878,Math.min(85.05112878,p[0]))*rad
  return [R*p[1]*rad,R*Math.log(Math.tan(Math.PI/4+y/2))]
}

// The vector route, satellite layer and pin all use this one projection.
// Zepp IMG angles are clockwise, so heading-up requires a negative rotation.
export function viewport(fix, radius, heading) {
  const [x,y]=mercator(fix)
  const top=(Math.round(heading)+360)%360
  const cos=Math.cos(top*rad),sin=Math.sin(top*rad)
  const scale=103*Math.cos(fix[0]*rad)/radius
  return {x,y,scale,top,point(east,north) {
    const dx=east-x,dy=y-north
    return [227+scale*(cos*dx+sin*dy),227+scale*(-sin*dx+cos*dy)]
  }}
}

export function snapshot(v) {
  if (!(v.scale>0)) return null
  const half=Math.ceil(420/v.scale)
  const step=Math.max(5,Math.round(half/12))
  const frame={x:Math.round(v.x/step)*step,y:Math.round(v.y/step)*step,half}
  return validURL(mapURL(frame)) ? frame : null
}

export function placement(frame,v) {
  if (!frame || !v) return null
  const edge=frame.half*v.scale
  const margin=edge-Math.max(Math.abs(frame.x-v.x),Math.abs(frame.y-v.y))*v.scale
  if (margin<255 || edge>700) return null
  const [cx,cy]=v.point(frame.x,frame.y)
  const r=Math.round(edge)
  return {margin,style:{x:Math.round(cx)-r,y:Math.round(cy)-r,w:r*2,h:r*2,
    center_x:r,center_y:r,auto_scale:true,angle:(360-v.top)%360,alpha:220}}
}

// One file on screen and at most one incoming transfer. A delayed image
// can be installed only if it still covers the latest position and zoom.
export function imagery(download,show,remove,refresh,now=()=>Date.now()) {
  let active=true, current=null, pending=false, view=null, next=0, failed=false
  function discard(frame){
    if(frame && frame.path) {try{remove(frame.path)}catch(_){}}
  }
  function hide(){
    show(null)
    discard(current)
    current=null
  }
  function update(v) {
    if(!active)return ''
    const mode=v && v.mode || 'satellite'
    if (current && current.mode!==mode)hide()
    view=v
    if (!v) {
      if(current)hide()
      return ''
    }
    const pos=placement(current,v)
    if(pos)show({...pos.style,src:current.path})
    else if(current)hide()
    if(!pending && now()>=next && (!pos || pos.margin<345 || pos.style.w>1020)) {
      const frame=snapshot(v)
      if(!frame)return 'Chỉ tuyến'
      frame.mode=mode
      pending=true
      next=now()+8000
      Promise.resolve().then(()=>{
        if(!active || !view)return null
        return download(mapURL(frame,mode),{convertImage:true,timeout:45000})
      }).then(path=>{
        if(!path)return
        frame.path=path
        const visible=placement(frame,view)
        if(!active || !visible || (view.mode||"satellite")!==mode) {discard(frame);return}
        try {show({...visible.style,src:path})} catch(err){discard(frame);throw err}
        const old=current
        current=frame
        failed=false
        discard(old)
      }).catch(()=>{
        failed=true
        next=now()+25000
      }).then(()=>{
        pending=false
        if(active && view)refresh()
      })
    }
    return pos ? 'EOX · OSM' : pending ? 'Đang tải ảnh' : failed ? 'Lỗi ảnh · Chỉ tuyến' : 'Chỉ tuyến'
  }
  return {update,close(){
    active=false
    view=null
    if(current)hide()
  }}
}
