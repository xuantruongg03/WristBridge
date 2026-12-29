// Run the actual page callbacks against fake Zepp widgets and a controllable clock.
import {readFileSync} from 'node:fs'
import vm from 'node:vm'
import * as track from '../page/track.js'
import * as satellite from '../page/satellite.js'
import {fitScreen} from '../page/screen.js'
import * as hud from '../page/hud.js'
const source=readFileSync(new URL('../page/index.js',import.meta.url),'utf8').replace(/^import .*$/mg,'')
export const tick=()=>new Promise(resolve=>setImmediate(resolve))
export async function watch(data,download) {
  let page,now=1,fix=null,timer=null
  const widgets=[],ops=[],removed=[]
  const BasePage=p=>p
  BasePage.use=()=>{}
  const context={fitScreen,getDeviceInfo:()=>data.screen||{width:454,height:454},...track,...satellite,...hud, BasePage,pagePlugin:{},Page(p){page=p},
    widget:{CANVAS:'canvas',TEXT:'text',IMG:'img',BUTTON:'button',FILL_RECT:'rect'},
    event:{CLICK_UP:'click'},prop:{MORE:'more',TEXT:'text',VISIBLE:'visible'},
    align:{CENTER_H:0,CENTER_V:0}, Date:{now:()=>now},
    setTimeout(fn){timer=fn;return 1},clearTimeout(){timer=null},
    readdirSync:()=>[],rmSync:({path})=>removed.push(path),
    Geolocation:class {
      getStatus(){return fix?'A':'V'}
      getLatitude(){return fix[0]}
      getLongitude(){return fix[1]}
      onChange(fn){this.fn=fn}
      offChange(){this.fn=null}
      start(){this.running=true}
      stop(){this.running=false}
    },
    createWidget(type,options){
      const widget={type,...options,visible:true,
        setProperty(k,v){if(k==='more')Object.assign(this,v);else this[k]=v},
        clears:0,clear(){this.clears++;ops.length=0},setPaint(){},
        drawLine(o){ops.push({type:'line',...o})},
        drawCircle(o){ops.push({type:'circle',...o})},
        drawRect(o){ops.push({type:'rect',...o})},
        addEventListener(k,fn){this[k]=fn}
      }
      widgets.push(widget)
      return widget
    }}
  vm.runInNewContext(source,context)
  page.request=async()=>data
  page.downloadFile=download
  page.build()
  await tick()
  return {page,widgets,ops,removed,move(ms,p){
    now+=ms
    fix=p
    if(page.gps?.fn)page.gps.fn()
    if(timer){const fn=timer;timer=null;fn()}
  }}
}
