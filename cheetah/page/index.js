import {BasePage} from '@zeppos/zml/base-page'
import {pagePlugin} from '@zeppos/zml/file-pipeline/page'
import {createWidget,widget,align,prop,event} from '@zos/ui'
import {setTimeout,clearTimeout} from '@zos/timer'
import {getDeviceInfo} from '@zos/device'
import {fitScreen} from './screen'
import {Geolocation} from '@zos/sensor'
import {rmSync,readdirSync} from '@zos/fs'
import {readTrack,project,focus,speed,course,radius,fmt,guide,previewPoint} from './track'
import {imagery,viewport} from './satellite'
import {sea,mint,gold,white,disk,route,pointer,panel,strings} from './hud'

BasePage.use(pagePlugin)
const screen={x:0,y:0,w:454,h:454}
const text=(control,value)=>control.setProperty(prop.TEXT,value)
const visible=(control,value)=>control.setProperty(prop.VISIBLE,!!value)
function cleanup(){
  for(const path of ['','download']){
    try {
      for(const name of readdirSync({path})||[]){
        if(/^converted-zml-download-\d+-\d+-\d+\.png$/.test(name))
          rmSync({path:(path?path+'/':'')+name})
      }
    }catch(_){}
  }
}

Page(BasePage({
  build(){
    this.live=true
    this.north=false
    this.level=0
    this.zoom=false
    this.bearing=null
    cleanup()
    const display=fitScreen(getDeviceInfo())
    this.display=display
    const create=(kind,opts)=>createWidget(kind,display.box(opts))
    createWidget(widget.FILL_RECT,{...display.full,color:sea})
    this.image=createWidget(widget.IMG)
    visible(this.image,false)
    const bottom=display.canvasBottom
    if (bottom<display.full.h) {
      this.panelEnd=createWidget(widget.FILL_RECT,{x:0,y:bottom,w:display.full.w,h:display.full.h-bottom,color:0x03090e})
    }
    this.canvas=create(widget.CANVAS,screen)
    this.brush=display.brush(this.canvas)
    this.earth=imagery((url,options)=>this.downloadFile(url,options),style=>{
      if(style)this.image.setProperty(prop.MORE,display.box(style))
      visible(this.image,style)
    },path=>rmSync({path}),()=>this.paint())

    const label=(x,y,w,h,size,color)=>create(widget.TEXT,{
      x,y,w,h,text:'',text_size:size,color,align_h:align.CENTER_H,align_v:align.CENTER_V
    })
    const button=(x,y,w,h,title,size,click)=>create(widget.BUTTON,{
      x,y,w,h,text:title,text_size:size,color:mint,radius:Math.floor(h/2),
      normal_color:0x102733,press_color:0x245466,click_func:click
    })
    this.top=button(125,26,204,38,'WristBridge',17,()=>{
      if(!this.close)return
      if(this.zoom)this.north=!this.north
      else this.zoom=true
      this.paint()
    })
    const adjust=step=>{
      if(!this.close)return
      this.level=step?Math.max(-2,Math.min(2,this.level+step)):0
      this.paint()
    }
    this.minus=button(54,286,66,66,'−',38,()=>adjust(-1))
    this.plus=button(334,286,66,66,'+',38,()=>adjust(1))
    this.auto=button(155,289,144,60,'Tự động',20,()=>adjust(0))
    this.back=button(141,359,172,46,'Chỉ đường',19,()=>this.exitZoom())
    this.canvas.addEventListener(event.CLICK_UP,()=>{
      if(!this.close)return
      if(this.zoom)this.exitZoom()
      else {this.zoom=true;this.paint()}
    })
    this.center=label(32,179,390,96,23,white)
    text(this.center,'Đang nhận tuyến…')
    this.title=label(133,253,197,38,25,mint)
    this.distance=label(133,288,197,67,52,white)
    this.road=label(78,352,298,31,21,white)
    this.remaining=label(104,384,246,29,19,mint)
    this.then=label(335,271,54,29,18,white)
    this.speedText=label(31,146,62,34,23,white)
    this.unit=label(34,179,56,19,14,white)
    this.warning=label(107,68,240,34,18,sea)
    this.credit=label(141,414,172,22,14,0xd4e6ec)
    this.summary=label(99,366,256,42,23,white)
    this.controls(false)
    this.request({method:'route'}).then(data=>{
      if(!this.live)return
      this.track=readTrack(data.track)
      this.level=this.track.level || 0
      this.points=this.track.points
      this.basemap=data.basemap || (data.satellite?'satellite':'none')
      this.sim=data.simulation===true
      if(!this.points.length || !(project(this.points,null).length>0)){
        text(this.center,'Dán mã tuyến trong Zepp')
        return
      }
      text(this.center,'')
      if(this.sim){
        const started=Date.now()
        const length=project(this.points,null).length
        const advance=()=>{
          if(!this.live)return
          const at=Math.min(length,(Date.now()-started)*.009)
          this.position(previewPoint(this.points,at))
          if(at<length)this.timer=setTimeout(advance,1000)
        }
        advance()
        return
      }
      this.position(null)
      try{
        this.gps=new Geolocation()
        this.change=()=>{
          if(!this.live)return
          if(this.gps.getStatus()!=='A')return this.position(null)
          const fix=[this.gps.getLatitude(),this.gps.getLongitude()]
          this.position(Math.abs(fix[0])<=90 && Math.abs(fix[1])<=180?fix:null)
        }
        this.gps.onChange(this.change)
        this.gps.start()
      }catch(_){text(this.top,'Chưa có GPS')}
    }).catch(()=>{if(this.live)text(this.center,'Kiểm tra kết nối Zepp')})
  },
  exitZoom(){
    this.zoom=this.north=false
    this.paint()
  },
  controls(active){
    const show=active && this.zoom
    if(this.controlsActive===active && this.controlsZoom===show)return
    this.controlsActive=active
    this.controlsZoom=show
    for(const item of [this.minus,this.plus,this.auto,this.back])visible(item,show)
    for(const item of [this.title,this.distance,this.road,this.remaining,this.then,
      this.speedText,this.unit,this.warning])visible(item,active && !show)
    if(this.panelEnd)visible(this.panelEnd,active && !show)
    visible(this.summary,!active)
  },
  position(fix){
    if(!this.live)return
    if(!fix && this.fix===null)return
    this.fix=fix
    if(!fix){
      this.sample=this.anchor=this.speed=this.bearing=null
    }else{
      const now={p:fix,time:Date.now()}
      const heading=course(this.anchor,now,this.bearing)
      // Refresh the course baseline even while riding straight. Keeping the
      // same anchor indefinitely made heading snap north every 12 seconds.
      if(!this.anchor || now.time-this.anchor.time>12000 ||
          (now.time-this.anchor.time>=750 && Math.hypot(
            fix[0]-this.anchor.p[0],(fix[1]-this.anchor.p[1])*Math.cos(fix[0]*Math.PI/180)
          )*111195>=6))this.anchor=now
      this.bearing=heading
      if(!this.sample || now.time-this.sample.time>=4000){
        this.speed=speed(this.sample,now)
        this.sample=now
      }
    }
    // Keep tracking speed and course on each fix. Repaint immediately after a GPS
    // transition or a move, but collapse stationary noise relative to the last drawn fix.
    const prior=this.drawn
    if(fix && prior && !this.sim && this.speed===this.drawnSpeed && this.bearing===this.drawnCourse &&
        Date.now()-this.drawnAt<5000 && Math.hypot(fix[0]-prior[0],
        (fix[1]-prior[1])*Math.cos(fix[0]*Math.PI/180))*111195<1.5)return
    this.paint()
  },
  paint(){
    if(!this.live || !this.points)return
    const fix=this.fix
    const map=project(this.points,fix)
    const c=this.brush
    this.drawn=fix
    this.drawnAt=Date.now()
    this.drawnSpeed=this.speed
    this.drawnCourse=this.bearing
    c.clear(screen)
    this.close=!!fix && map.deviation<=50
    if(!this.close){
      this.zoom=this.north=false
      this.controls(false)
      this.earth.update(null)
      text(this.credit,'')
      route(c,map.path.slice(1).map((p,i)=>[map.path[i],p]))
      disk(c,...map.path[0],10,mint)
      disk(c,...map.path[map.path.length-1],11,0xff6546)
      if(map.pin)disk(c,...map.pin,10,white)
      text(this.top,fix?'Lệch tuyến · Bắc ↑':'Bắc ↑ · Chờ GPS')
      text(this.summary,fix?'Cách '+fmt(map.deviation):'Tuyến '+fmt(map.length))
      return
    }
    const cue=guide(this.track.events,map,this.track.minutes)
    const key=cue.kind+'-'+cue.at
    if(this.cueKey!==key)this.zoom=this.north=false
    this.cueKey=key
    this.controls(true)
    const extent=radius(map.length,Math.min(cue.meters,map.bend),this.speed,this.level)
    const v=viewport(fix,extent,this.north?0:this.bearing||0)
    v.mode=this.basemap
    const status=this.earth.update(['satellite','day','night'].includes(v.mode)?v:null)
    const frame=focus(this.points,fix,extent,v.top,196)
    route(c,frame.segments)
    if(frame.finish)disk(c,...frame.finish,10,0xff6442)
    // Only the explicit north-up overview draws a compass-relative pointer.
    pointer(c,this.bearing==null || this.north ? this.bearing : v.top,v.top)
    text(this.credit,this.zoom && this.sim?'MÔ PHỎNG':status||'WB · Chỉ tuyến')
    const mode=this.north?'Cố định Bắc':'Theo hướng đi'
    const heading=this.bearing==null?'GPS':['Bắc','ĐB','Đông','ĐN','Nam','TN','Tây','TB'][Math.round(this.bearing/45)%8]
    text(this.top,this.zoom?mode:(this.sim?'MÔ PHỎNG · ':'')+heading+'  ·  ±')
    if(this.zoom){
      text(this.auto,['0,5×','0,7×','Tự động','1,4×','2×'][this.level+2])
      return
    }
    const row=strings(cue)
    panel(c,cue,this.speed)
    text(this.speedText,this.speed==null?'':String(this.speed))
    text(this.unit,this.speed==null?'':'km/h')
    text(this.warning,row.warning)
    text(this.title,cue.title.toUpperCase())
    this.distance.setProperty(prop.MORE,{text:row.distance,text_size:this.display.px(row.size),color:cue.meters<=50?gold:white})
    text(this.then,cue.after?'rồi':'')
    this.road.setProperty(prop.MORE,{text:row.road,text_size:this.display.px(row.roadSize)})
    text(this.remaining,cue.total)
  },
  onDestroy(){
    this.live=false
    if(this.timer!=null)clearTimeout(this.timer)
    if(this.earth)this.earth.close()
    if(this.gps){this.gps.offChange(this.change);this.gps.stop()}
  }
}))
