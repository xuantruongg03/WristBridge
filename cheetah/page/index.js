import { BasePage } from '@zeppos/zml/base-page'
import { createWidget, widget, align, prop } from '@zos/ui'
import { Geolocation } from '@zos/sensor'
import { readTrack, project, upcoming, focus, speed, course, radius } from './track'

const sea = 0x081820
const mint = 0x69f4cd
const white = 0xffffff
const fmt = m => m < 1000 ? Math.round(m)+' m' : (m/1000).toFixed(1).replace('.',',')+' km'

Page(BasePage({
  build() {
    this.live = true
    this.canvas = createWidget(widget.CANVAS, {x:0,y:0,w:454,h:454})
    this.canvas.drawRect({ x:0,y:0,w:454,h:454,color:sea })
    const label = (y,w,h,size,color,text) => createWidget(widget.TEXT, {
      x: (454-w)/2, y, w, h, text, text_size:size, color,
      align_h:align.CENTER_H, align_v:align.CENTER_V
    })
    this.north=false
    this.level=0
    this.bearing=null
    const button=(x,y,w,h,text,size,click)=>createWidget(widget.BUTTON,{
      x,y,w,h,text,text_size:size,color:mint,radius:Math.floor(h/2),
      normal_color:0x153541,press_color:0x245466,click_func:click
    })
    this.top=button(107,36,240,50,'WristBridge',20,()=>{
      if (!this.fix) return
      this.north=!this.north
      this.renderRoute(this.fix)
    })
    const zoom=step=>{
      if (!this.fix) return
      this.level=step ? Math.max(-2,Math.min(2,this.level+step)) : 0
      this.renderRoute(this.fix)
    }
    this.minus=button(17,196,62,62,'−',38,()=>zoom(-1))
    this.plus=button(375,196,62,62,'+',38,()=>zoom(1))
    this.auto=button(28,270,66,46,'Auto',19,()=>zoom(0))
    this.controls(false)
    this.center = label(182,400,90,25,white,'Đang nhận tuyến…')
    this.bottom = label(317,300,44,32,0xffdb49,'')
    this.distance = label(360,238,57,43,white,'')
    this.summary = label(367,256,41,24,white,'')
    this.request({ method:'route' }).then(data => {
      if (!this.live) return
      const track = readTrack(data.track)
      this.points = track.points
      this.events = track.events
      if (!this.points.length) {
        this.center.setProperty(prop.TEXT,'Dán mã tuyến trong Zepp')
        return
      }
      this.center.setProperty(prop.TEXT,'')
      this.renderRoute(null)
      try {
        this.gps = new Geolocation()
        this.change = () => {
          if (!this.live) return
          if (this.gps.getStatus() !== 'A') return this.renderRoute(null)
          const fix = [this.gps.getLatitude(),this.gps.getLongitude()]
          if (Math.abs(fix[0])<=90 && Math.abs(fix[1])<=180) this.renderRoute(fix)
        }
        this.gps.onChange(this.change)
        this.gps.start()
      } catch (_) { this.top.setProperty(prop.TEXT,'Chưa có GPS') }
    }).catch(() => {
      if (this.live) this.center.setProperty(prop.TEXT,'Kiểm tra kết nối Zepp')
    })
  },
  controls(show) {
    for(const control of [this.minus,this.plus,this.auto]) control.setProperty(prop.VISIBLE,show)
  },
  renderRoute(fix) {
    this.fix=fix
    const map = project(this.points,fix)
    const off = fix && map.deviation>50
    const cue = upcoming(this.events, map)
    if (!fix) {
      this.anchor=null
      this.sample = null
      this.speed = null
      this.bearing=null
    } else {
      const now = {p:fix,time:Date.now()}
      // Update heading independently from the four-second speed estimate.
      const heading=course(this.anchor,now,this.bearing)
      if (!this.anchor || heading!==this.bearing || now.time-this.anchor.time>12000) this.anchor=now
      this.bearing=heading
      if (!this.sample || now.time-this.sample.time >= 4000) {
        this.speed = speed(this.sample,now)
        this.sample = now
      }
    }
    const c = this.canvas
    c.clear()
    c.drawRect({x:0,y:0,w:454,h:454,color:sea})
    const path = map.path
    const line = (a,b,color=mint) => c.drawLine({x1:a[0],y1:a[1],x2:b[0],y2:b[1],color,line_width:6})
    const close = !!fix && !off
    const top=(!this.north && this.bearing!=null) ? this.bearing : 0
    const extent=radius(map.length,cue && cue.meters<120,this.speed,this.level)
    const window = close && focus(this.points,fix,extent,top)
    this.controls(close)
    this.auto.setProperty(prop.TEXT,['0,5×','0,7×','Auto','1,4×','2×'][this.level+2])
    if (window) {
      for (const pair of window.segments) line(pair[0],pair[1])
    } else {
      for (let i=1;i<path.length;i++) line(path[i-1],path[i])
    }
    const dot = ([x,y],color) => {
      c.drawCircle({center_x:x,center_y:y,radius:12,color:white})
      c.drawCircle({center_x:x,center_y:y,radius:8,color})
    }
    if (window) {
      if (window.finish) dot(window.finish,0xff6840)
      if (this.bearing==null) dot([227,203],0x1960fb)
      if (this.bearing!=null) {
        const a=(this.bearing-top)*Math.PI/180
        const offset=(side,forward)=>[Math.round(227+side*Math.cos(a)+forward*Math.sin(a)),
          Math.round(203+side*Math.sin(a)-forward*Math.cos(a))]
        const tip=offset(0,23)
        const back=offset(0,-6)
        for(const side of [-16,16]){
          line(offset(side,-14),tip,white)
          line(offset(side,-14),back,white)
        }
        line(back,offset(0,11),0x1960fb)
      }
    } else {
      dot(path[0],0x0d8b74)
      dot(path[path.length-1],0xff6840)
      if (map.pin) dot(map.pin,0x1960fb)
    }
    const status = this.speed == null ? 'GPS' : '~'+this.speed+' km/h'
    this.top.setProperty(prop.TEXT, !fix ? '↑ Bắc · Chờ GPS' : off ? 'Lệch tuyến · Bắc ↑' : (this.north?'Bắc ↑':this.bearing==null?'Chờ hướng':'Hướng đi')+' · '+status)
    if(close){
      c.drawRect({x:62,y:319,w:330,h:104,color:0x03090e})
      c.drawRect({x:198,y:317,w:58,h:3,color:mint})
    }
    this.bottom.setProperty(prop.TEXT, !close ? '' : cue ? cue.label : 'Còn lại')
    this.distance.setProperty(prop.TEXT, !close ? '' : cue ? cue.meters+' m' : fmt(map.remaining))
    this.summary.setProperty(prop.TEXT, close ? '' : (off?'Cách ':'Tuyến ')+fmt(off?map.deviation:map.remaining))
  },
  onDestroy() {
    this.live=false
    if (this.gps) { this.gps.offChange(this.change); this.gps.stop() }
  }
}))
