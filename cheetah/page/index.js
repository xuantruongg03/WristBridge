import { BasePage } from '@zeppos/zml/base-page'
import { createWidget, widget, align, prop } from '@zos/ui'
import { Geolocation } from '@zos/sensor'
import { readTrack, project, upcoming, focus, speed } from './track'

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
    this.top = label(36,232,42,22,mint,'WristBridge')
    this.center = label(182,400,90,25,white,'Đang nhận tuyến…')
    this.bottom = label(368,246,46,25,white,'')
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
  renderRoute(fix) {
    const map = project(this.points,fix)
    const off = fix && map.deviation>50
    const cue = upcoming(this.events, map)
    if (!fix) {
      this.sample = null
      this.speed = null
    } else {
      const now = {p:fix,time:Date.now()}
      if (!this.sample || now.time-this.sample.time >= 4000) {
        this.speed = speed(this.sample,now)
        this.sample = now
      }
    }
    const c = this.canvas
    c.clear()
    c.drawRect({x:0,y:0,w:454,h:454,color:sea})
    const path = map.path
    const line = (a,b) => c.drawLine({x1:a[0],y1:a[1],x2:b[0],y2:b[1],color:mint,line_width:6})
    const close = fix && !off && map.length>550
    const window = close && focus(this.points,fix,cue && cue.meters<120 ? 160 : this.speed>45 ? 500 : 290)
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
      dot([227,227],0x1960fb)
    } else {
      dot(path[0],0x0d8b74)
      dot(path[path.length-1],0xff6840)
      if (map.pin) dot(map.pin,0x1960fb)
    }
    const status = this.speed == null ? 'GPS' : '~'+this.speed+' km/h'
    this.top.setProperty(prop.TEXT, !fix ? '↑ Bắc · Chờ GPS' : off ? 'Lệch tuyến' : '↑ Bắc · '+status)
    this.bottom.setProperty(prop.TEXT, cue ? cue.label+' '+cue.meters+' m' : off ? 'Cách '+fmt(map.deviation) : (fix?'Còn ':'Tuyến ')+fmt(map.remaining))
  },
  onDestroy() {
    this.live=false
    if (this.gps) { this.gps.offChange(this.change); this.gps.stop() }
  }
}))
