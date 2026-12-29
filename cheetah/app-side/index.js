import { BaseSideService } from '@zeppos/zml/base-side'
import { sidePlugin } from '@zeppos/zml/file-pipeline/side'
import { validURL, mapMode } from '../shared/earth.js'

// The stock pipeline assumes PNG input. Zepp selects its native image decoder
// by file extension. Keep the downloaded JPEG and the converted image separate.
function earthDownload(host) {
  const download=host.download.bind(host)
  return {
    download(url, options) {
      const mode=mapMode(host.settings)
      if (!validURL(url, mode) ||
          !/^zml-download-[0-9-]+\.png$/.test(options.filePath)) {
        throw new Error('Nền chưa bật hoặc vùng ảnh không hợp lệ')
      }
      return download(url,{...options,filePath:mode==='night'?options.filePath:options.filePath.replace(/\.png$/,'.jpg')})
    }
  }
}
earthDownload.pluginId='bridge.earth'
earthDownload.requires=['zml.download']
BaseSideService.use(earthDownload).use(sidePlugin)
AppSideService(BaseSideService({
  onRequest(req,res) {
    if (req.method!=='route') return res('unsupported')
    const value=this.settings.getItem('track') || ''
    res(null,{
      track:typeof value==='string' && value.length<2048 ? value : '',
      basemap:mapMode(this.settings),
      simulation:this.settings.getItem('simulation')==='1'
    })
  }
}))
