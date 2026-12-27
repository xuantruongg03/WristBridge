import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { decode, project } from '../page/track.js'
const app = JSON.parse(readFileSync(new URL('../app.json', import.meta.url)))
assert.equal(app.targets.round.designWidth,454)
assert.deepEqual(app.targets.round.platforms.map(e=>e.deviceSource),[8192256,8192257])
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
