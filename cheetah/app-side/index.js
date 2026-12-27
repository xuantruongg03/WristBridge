import { BaseSideService } from '@zeppos/zml/base-side'
AppSideService(BaseSideService({
  onRequest(req, res) {
    if (req.method !== 'route') return res('unsupported')
    const value = this.settings.getItem('track') || ''
    res(null, { track: typeof value === 'string' && value.length < 2048 ? value : '' })
  }
}))
