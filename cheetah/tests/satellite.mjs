import assert from 'node:assert/strict'
import {viewport,mercator,snapshot,placement,imagery} from '../page/satellite.js'
import {mapURL,validURL} from '../shared/earth.js'
import {readTrack,guide,previewPoint,project} from '../page/track.js'

const rich=readTrack('WB3.0.0.0.2s.2s.0!13|10|2100|93uw.3:Nguyễn Huệ|l5sc:A')
assert.equal(rich.minutes,13)
assert.equal(rich.events[2].at,.5)
const cue=guide(rich.events,project(rich.points,previewPoint(rich.points,0)),rich.minutes)
assert.equal(cue.title,'Lối ra 3')
assert.equal(cue.after,10)
assert.equal(cue.meters,111)
assert.equal(cue.road,'Nguyễn Huệ')
assert.match(cue.total,/13 phút/)
assert.equal(cue.hazard.label,'Đèn đỏ')
for(const text of ['!9|23uw.2','!60|90|7z|80','!0|21:road','!6000','!0|90.1:X:Z'])
  assert.deepEqual(readTrack('WB3.0.0.0.2s.2s.0'+text).points,[])
const here=[10.771274,106.694621]
const base=viewport(here,290,0)
const image=snapshot(base)
const url=mapURL(image)
assert(validURL(url))
for(const wrong of [url+'&foo',url.replace('240','500'),url.replace('https','http'),url.replace(/BBOX=.*/,'BBOX=1,1,2,3')])
  assert(!validURL(wrong))
for(let h=0;h<360;h++){
  const v=viewport(here,290,h)
  const {style:s}=placement(image,v)
  assert.deepEqual(v.point(...mercator(here)),[227,227])
  assert.equal((s.angle+h)%360,0)
  // Reproject the fix through the native image transform, independently
  // from the route's screen-space geometry.
  const dx=(v.x-image.x)*s.w/(image.half*2),dy=(image.y-v.y)*s.h/(image.half*2)
  const a=s.angle*Math.PI/180
  assert(Math.abs(s.x+s.center_x+dx*Math.cos(a)-dy*Math.sin(a)-227)<1)
  assert(Math.abs(s.y+s.center_y+dx*Math.sin(a)+dy*Math.cos(a)-227)<1)
}
let now=0,visible=null
const removed=[],pending=[]
const wait=()=>new Promise(resolve=>setImmediate(resolve))
const earth=imagery((url,opt)=>new Promise((ok,fail)=>pending.push({url,opt,ok,fail})),
  style=>{visible=style},path=>removed.push(path),()=>{},()=>now)
earth.update(base)
earth.update(base)
await wait()
assert.equal(pending.length,1)
assert.equal(pending[0].opt.convertImage,true)
const there=viewport([11,107],290,35)
earth.update(there)
pending.shift().ok('late')
await wait()
assert.equal(visible,null)
assert.deepEqual(removed,['late'])
now=8000
earth.update(there)
await wait()
pending.shift().ok('good')
await wait()
assert.equal(visible.src,'good')
assert.match(earth.update(there),/EOX/)
earth.update(null)
assert.equal(visible,null)
assert.deepEqual(removed,['late','good'])
now+=8000
earth.update(base)
await wait()
pending.shift().fail(Error('offline'))
await wait()
assert.match(earth.update(base),/Lỗi/)
now+=25000
earth.update(base)
await wait()
earth.close()
pending.shift().ok('afterClose')
await wait()
assert.deepEqual(removed,['late','good','afterClose'])
assert.equal(visible,null)

// Exercise the actual ZML plugin registration and the phone-side opt-in.
let side
globalThis.AppSideService=s=>{side=s}
globalThis.network={downloader:{downloadFile:o=>o}}
await import('../app-side/index.js')
const file={filePath:'zml-download-1-2-3.png'}
side.settings={getItem:()=>null}
assert.throws(()=>side.download(url,file))
side.settings={getItem:()=> '1'}
assert.throws(()=>side.download('https://example.org',file))
assert.throws(()=>side.download(url,{filePath:'../other.png'}))
assert.match(side.download(url,file).filePath,/\.jpg$/)
console.log('WB3, 360 raster alignments, late files, offline retry, cleanup and Zepp opt-in passed')

for(const mode of ['day','night']) {
  const layerURL=mapURL(image,mode)
  assert(validURL(layerURL,mode))
  assert(!validURL(url,mode))
  assert(!validURL(layerURL,'none'))
  assert(!validURL(layerURL+'&key=other',mode))
  side.settings={getItem:key=>key==='basemap'?mode:null}
  assert.throws(()=>side.download(url,file))
  assert.match(side.download(layerURL,file).filePath,mode==='night'?/\.png$/:/\.jpg$/)
}

for(const level of [-2,-1,0,1,2]){
  const packet=readTrack('WB4.0.0.0.2s.2s.0!13!'+level+'|10|2100|93uw.3:Nguyễn Huệ|l5sc:A')
  assert.equal(packet.level,level)
  assert.equal(packet.minutes,13)
  assert.deepEqual(packet.points,rich.points)
  assert.deepEqual(packet.events,rich.events)
}
for(const field of ['', '3','-3','1.5','01','-0','+1','0!1',' '])
  assert.deepEqual(readTrack('WB4.0.0.0.2s!9!'+field).points,[])
assert.deepEqual(readTrack('WB4.0.0.0.2s!9').points,[])
assert.deepEqual(readTrack('WB3.0.0.0.2s!9!2').points,[])
assert.equal(rich.level,0)
