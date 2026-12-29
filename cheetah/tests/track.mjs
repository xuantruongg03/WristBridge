import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { decode, project } from '../page/track.js'
const app = JSON.parse(readFileSync(new URL('../app.json', import.meta.url)))
assert.equal(app.targets.round.designWidth,454)
for (const id of [8192256,8192257]) assert(app.targets.round.platforms.some(p=>p.deviceSource===id))
for(const text of ['WB1','','WB1.a.b','WB1.a.b.1.1x#','WB1.hello.0.0.0','WB1.0.0.1', 'WB1'+'.1.0'.repeat(113)]) {
  assert.deepEqual(decode(text),[])
}
// Same encoding produced by the Android test.
const path = decode('WB1.0.0.0.2s.2s.0')
assert.deepEqual(path,[[0,0],[0,.001],[.001,.001]])
const mid = project(path,[0,.001])
assert.equal(Math.round(mid.remaining),111)
assert.equal(mid.deviation,0)
assert.equal(project(path,[.001,.001]).remaining,0)
assert.deepEqual(mid.pin,mid.path[1])
for(let d=0;d<360;d++) {
  const a=d*Math.PI/180
  const p=project([[21,105],[21+Math.cos(a),105+Math.sin(a)]],[21.25,105.25])
  for (const [x,y] of [...p.path,p.pin]) {
    assert.ok(Math.hypot(x-227,y-227)+12<227)
    assert.ok(y-12>=87 && y+12<367)
  }
}
assert.equal(project(path,null).pin,null)
console.log('454px viewer · WB1 transport, endpoints, remaining, 360 bearings and cap clearance passed')
import { readTrack, upcoming, focus, speed } from '../page/track.js'
const t = readTrack('WB2.0.0.0.2s.2s.0|63uw|17ps')
assert.deepEqual(t.points, path)
assert.deepEqual(upcoming(t.events,project(path,[0,0])),{label:'Rẽ trái',meters:111})
assert.equal(upcoming(t.events,mid).label,'Camera')
assert.equal(upcoming(t.events,project(path,[0.1,0.1])),null)
for(const tail of ['|6xxx','|60|','|60x|71','|00']) assert.equal(readTrack('WB2.0.0.0.2s'+tail).points.length,0)
assert.equal(readTrack('WB1.0.0.0.2s').points.length,2)
assert.equal(speed({p:[0,0],time:0},{p:[0,0.001],time:10000}),40)
assert.equal(speed({p:[0,0],time:0},{p:[0,1],time:4000}),null)
for(let d=0;d<360;d++) {
  const a=d*Math.PI/180
  const detail=focus([[-Math.sin(a),-Math.cos(a)],[Math.sin(a),Math.cos(a)]],[0,0],160)
  assert.equal(detail.segments.length,1)
  for(const [x,y] of detail.segments[0])assert.ok(Math.hypot(x-227,y-227)<104)
}
console.log('WB2 events, speed estimates and 360 close-up bearings passed')
import { course, radius } from '../page/track.js'
const start={p:[0,0],time:0}
assert.equal(course(start,{p:[0,.00001],time:4000},65),65)
assert.equal(course(start,{p:[0,.0001],time:4000},null),90)
assert.equal(course(start,{p:[0,.0001],time:14000},90),null)
assert.equal(radius(800,350,10,2),59)
assert.equal(radius(800,35,10,-9),130)
assert.equal(radius(800,800,60,0),175)
for(let degrees=0;degrees<360;degrees++) {
  const a=degrees*Math.PI/180
  const p=[Math.cos(a)*.002,Math.sin(a)*.002]
  const detail=focus([[0,0],p],[0,0],160,degrees)
  assert.deepEqual(detail.segments[0],[[227,227],[227,124]])
}
console.log('Cheetah heading hold, 360 course-up projections and zoom limits passed')
assert.equal(course(start,{p:[0,-.0001],time:1000},90),270)
assert.equal(course(start,{p:[.0001,0],time:1000},270),0)
assert.equal(course(start,{p:[0,.00001],time:1000},135),135)
for (const [code,label] of [[6,'Rẽ trái'],[7,'Rẽ phải'],[8,'Quay đầu'],[9,'Vòng xuyến']]) {
  const event=upcoming([{kind:code,at:.5}],project(path,[0,0]))
  assert.equal(event.label,label)
  assert.equal(event.meters,111)
}

assert.equal(radius(800,110,30,0),103)
assert.equal(radius(800,42,30,0),65)
assert.equal(radius(800,42,30,2),36)
assert(Math.abs(project([[0,0],[0,.001],[.001,.001]],[0,.00055]).bend-50)<1)
