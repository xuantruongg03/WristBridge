import assert from 'node:assert/strict'
import {watch,tick} from './runtime.mjs'
const track='WB3.0.0.0.2s.2s.0!2|63uw:Pasteur|75sc:Huế'
let files=0
const live=await watch({track,satellite:true},async()=> 'img'+(++files))
const p=live.page
assert.equal(p.gps.running,true)
assert.equal(p.image.visible,false)
assert.equal(files,0)
live.move(0,[0,0])
await tick()
assert(p.image.visible)
assert.equal(p.title.text,'RẼ TRÁI')
assert.equal(p.road.text,'Pasteur')
assert.equal(p.then.text,'rồi')
assert.equal(p.distance.text,'111 m')
for(let n=1;n<=15;n++){
  live.move(1000,[0,n*.000055])
  assert.equal(p.bearing,90)
  assert.equal(p.image.angle,270)
}
assert.equal(p.distance.text,'19 m')
p.canvas.click()
assert.equal(p.title.visible,false)
p.top.click_func()
assert.equal(p.image.angle,0)
p.plus.click_func()
assert.equal(p.auto.text,'1,4×')
p.back.click_func()
assert.equal(p.north,false)
assert.equal(p.title.visible,true)
live.move(1000,[0,.001])
assert.equal(p.title.text,'RẼ PHẢI')
live.move(1000,null)
assert.equal(p.image.visible,false)
assert.equal(p.distance.visible,false)
assert.equal(p.bearing,null)
await tick()
p.onDestroy()
assert.equal(p.gps.running,false)
assert.equal(live.removed.length,files)
let count=0
const test=await watch({track,simulation:true},async()=>{count++})
assert.equal(test.page.gps,undefined)
test.move(4000)
assert.equal(test.page.distance.text,'75 m')
assert.match(test.page.top.text,/MÔ PHỎNG/)
assert.equal(count,0)
test.page.onDestroy()
test.move(8000)
assert.equal(test.page.distance.text,'75 m')
const offline=await watch({track,simulation:true,satellite:true},async()=>{throw Error('offline')})
assert.match(offline.page.credit.text,/Lỗi/)
assert.equal(offline.page.distance.text,'111 m')
assert(offline.ops.some(op=>op.type==='line' && op.color===0x378aff))
offline.page.onDestroy()
const old=await watch({track:'WB1.0.0.0.2s'})
old.move(0,[0,0])
assert.equal(old.page.title.text,'CÒN LẠI')
old.page.onDestroy()
console.log('Cheetah GPS, straight heading, zoom, imagery, fallback and separate simulation passed')

const {readFileSync}=await import('node:fs')
const models=JSON.parse(readFileSync(new URL('../catalog/zepp-models.json',import.meta.url)))
const app=JSON.parse(readFileSync(new URL('../app.json',import.meta.url)))
const ids=Object.values(models).flatMap(m=>m.ids)
assert.equal(new Set(ids).size,ids.length)
assert.deepEqual(app.targets.round.platforms.map(p=>p.deviceSource),ids)
for(const [name,{w:width,h:height}] of Object.entries(models)){
  const d=await watch({track,satellite:true,screen:{width,height}},async()=> 'view.png')
  const view=d.page
  d.move(0,[0,0])
  await tick()
  const pos=view.image
  assert.equal(pos.visible,true,name)
  assert(Math.abs(pos.x+pos.center_x-width*.5)<1.1,name)
  assert(Math.abs(pos.y+pos.center_y-view.canvas.y-227*width/454)<1.1,name)
  for(const widget of d.widgets)if(widget.type!=='img'){
    assert(widget.x>=0&&widget.y>=0&&widget.x+widget.w<=width+1&&widget.y+widget.h<=height+1,name)
  }
  const before=view.canvas.clears
  for(let i=0;i<60;i++)d.move(1000,[0,0])
  assert(view.canvas.clears-before<=14,name)
  const prior=view.canvas.clears
  d.move(100,[0,.00012])
  assert(view.canvas.clears>prior,name)
  d.move(10,null)
  assert.equal(view.image.visible,false,name)
  const idle=view.canvas.clears
  for(let i=0;i<20;i++)d.move(1000,null)
  assert.equal(view.canvas.clears,idle,name)
  d.move(50,[0,.00023])
  assert.equal(view.road.visible,true,name)
  // Sample a corner with the same moving pointer that ships on the watch.
  for (const point of [[0,.00045],[0,.00096],[.0001,.001],[.0002,.001]]) {
    d.move(1000,point)
    const tip=d.ops.find(o=>o.type==='line' && o.color===0x113775)
    assert(tip,name)
    assert(Math.abs(tip.x2+view.canvas.x-width/2)<=1,name)
    assert(Math.abs(tip.y2+view.canvas.y-(height/2-width*21/454))<=1,name)
    const tail=d.ops.find(o=>o.type==='line' && o.color===0x113775 && o.y2>tip.y2)
    assert(Math.abs(tail.y2+view.canvas.y-(height/2+width*6/454))<=1,name)
    if (width<height)assert.equal(view.panelEnd.visible,true)
  }
  view.canvas.click()
  assert.equal(view.plus.visible,true,name)
  if (width<height)assert.equal(view.panelEnd.visible,false)
  view.onDestroy()
  assert.equal(view.gps.running,false)
}
console.log(Object.keys(models).length+' Zepp profiles / '+ids.length+' device IDs: layout, GPS recovery, idle and controls passed')

for(const [basemap,expected] of [['day','osm_3857'],['night','streets_3857'],['none','']]) {
  const names=[]
  const w=await watch({track,basemap},async url=>{names.push(url);return 'tile.png'})
  w.move(0,[0,0])
  await tick()
  assert.equal(names.length,expected?1:0)
  if(expected)assert(names[0].includes('LAYERS='+expected+'&'))
  w.page.onDestroy()
}

for(const level of [-2,-1,1,2]){
  const saved=track.replace('WB3.','WB4.').replace('!2|','!2!'+level+'|')
  const ride=await watch({track:saved,simulation:true})
  const dial=ride.page
  assert.equal(dial.level,level)
  dial.canvas.click()
  assert.equal(dial.auto.text,['0,5×','0,7×','Tự động','1,4×','2×'][level+2])
  dial.auto.click_func()
  assert.equal(dial.level,0)
  dial.onDestroy()
  const next=await watch({track:saved})
  next.move(0,[0,0])
  assert.equal(next.page.level,level)
  next.page.onDestroy()
}
console.log('WB4 saved zoom, session overrides and reopening with GPS passed')
