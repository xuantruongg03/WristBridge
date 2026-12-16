// Optional server for the public Xiaomi Health read-only device list.
// Run behind HTTPS with request logging disabled. No third-party modules.
import { randomBytes } from 'node:crypto'
import { createServer } from 'node:http'
import { pathToFileURL } from 'node:url'

const ACCOUNT = 'https://account.xiaomi.com/oauth2/'
const DEVICES = 'https://hlthopen.io.mi.com/healthkit/deviceList'
const SCOPE = '200012'
const TTL = 300
const COOKIE = '__Host-wb-login'
const random = () => randomBytes(32).toString('base64url')

function header(res, name, value) {
  res.setHeader(name, value)
}

function page(res, status, title, message) {
  header(res, 'Content-Type', 'text/html; charset=utf-8')
  res.writeHead(status)
  // All text is fixed or a count. Never interpolate provider responses or identifiers.
  res.end('<!doctype html><html lang="vi"><meta charset="utf-8">' +
    '<meta name="viewport" content="width=device-width,initial-scale=1">' +
    '<title>WristBridge · Xiaomi</title><main><h1>WristBridge</h1><h2>' + title +
    '</h2><p>' + message + '</p><p>Bạn có thể đóng thẻ này và quay lại WristBridge.</p></main></html>')
}

async function readJson(send, url, options) {
  const response = await send(url, {
    ...options, redirect: 'error', signal: AbortSignal.timeout(10_000)
  })
  if (!response.ok) throw new Error('Unexpected status')
  let text = ''
  const decoder = new TextDecoder()
  for await (const chunk of response.body) {
    text += decoder.decode(chunk, { stream: true })
    if (text.length > 256 * 1024) throw new Error('Unexpected response size')
  }
  return JSON.parse((text + decoder.decode()).replace(/^&&&START&&&/, ''))
}

function countDevices(payload) {
  if (payload.code != null && payload.code !== 0) throw new Error('Device list rejected')
  const list = (payload.data ?? payload).bindList
  if (!Array.isArray(list)) throw new Error('Device list unavailable')
  let watches = 0
  let bands = 0
  for (const entry of list) {
    const info = entry?.bindInfo
    if (!info || typeof info !== 'object') throw new Error('Unexpected device')
    if (info.deviceCate === 5) watches++
    if (info.deviceCate === 6) bands++
  }
  return { total: list.length, watches, bands }
}

export function createAccountServer({ host, clientId, clientSecret }, send = fetch, now = Date.now) {
  if (!host || host.length > 253 || !/^(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$/.test(host) ||
      !/^[1-9][0-9]{0,18}$/.test(clientId) || !clientSecret?.trim()) {
    throw new Error('Configure WB_HOST, XIAOMI_CLIENT_ID and XIAOMI_CLIENT_SECRET on the server')
  }
  const origin = 'https://' + host
  const oauth = { client_id: clientId, redirect_uri: origin + '/xiaomi/callback' }
  const pending = new Map()

  function start(res) {
    const time = now()
    for (const [id, item] of pending) {
      if (item.expires <= time) pending.delete(id)
    }
    if (pending.size >= 1024) return page(res, 429, 'Quá nhiều lượt đăng nhập', 'Vui lòng thử lại sau.')
    const state = random()
    const session = random()
    pending.set(session, { state, expires: time + TTL * 1000 })
    const params = new URLSearchParams({
      ...oauth, pt: '0', response_type: 'code', scope: SCOPE, scope_provider: 'healthkit',
      skip_confirm: 'false', state
    })
    header(res, 'Set-Cookie', COOKIE + '=' + session + '; Secure; HttpOnly; Path=/; SameSite=Lax; Max-Age=' + TTL)
    res.writeHead(303, { Location: ACCOUNT + 'authorize?' + params })
    res.end()
  }

  async function callback(req, res, params) {
    const cookies = (req.headers.cookie ?? '').split(';').map(s => s.trim()).filter(s => s.startsWith(COOKIE + '='))
    const session = cookies.length === 1 ? cookies[0].slice(COOKIE.length + 1) : ''
    const item = pending.get(session)
    if (!item || item.expires <= now() || params.getAll('state').length !== 1 || params.get('state') !== item.state) {
      return page(res, 400, 'Phiên không hợp lệ hoặc đã hết hạn', 'Hãy đăng nhập lại từ WristBridge.')
    }
    pending.delete(session) // Consume before the first network operation, including on cancellation.
    header(res, 'Set-Cookie', COOKIE + '=; Secure; HttpOnly; Path=/; SameSite=Lax; Max-Age=0')
    const code = params.get('code')
    if (params.has('error') || params.getAll('code').length !== 1 || !code || code.length > 4096) {
      return page(res, 400, 'Chưa cấp quyền', 'Không nhận được mã xác nhận từ Xiaomi.')
    }

    const token = await readJson(send, ACCOUNT + 'token', {
      method: 'POST',
      body: new URLSearchParams({ ...oauth, grant_type: 'authorization_code', code, client_secret: clientSecret })
    })
    if (String(token.scope).trim() !== SCOPE || typeof token.access_token !== 'string' || !token.access_token) {
      return page(res, 403, 'Thiếu quyền đọc thiết bị', 'Kiểm tra quyền đã cấp cho WristBridge.')
    }
    // Two random uint32s followed by the current Unix minute, all in network order.
    const nonce = randomBytes(12)
    nonce.writeUInt32BE(Math.floor(now() / 60_000), 8)
    const devices = await readJson(send, DEVICES, {
      method: 'GET',
      headers: {
        'Content-Type': 'application/json',
        'X-Client-ID': clientId,
        'X-Client-Nonce': nonce.toString('base64url'),
        Authorization: 'Bearer ' + token.access_token
      }
    })
    const { total, watches, bands } = countDevices(devices)
    page(res, 200, 'Đã đăng nhập Xiaomi',
      'Số thiết bị được chia sẻ với WristBridge là ' + total + ' (đồng hồ ' + watches +
      ', vòng đeo tay ' + bands + ').</p><p>Quyền này không cấp AuthKey. Khóa trên điện thoại vẫn giữ nguyên.')
  }

  return createServer(async (req, res) => {
    header(res, 'Cache-Control', 'no-store')
    header(res, 'Referrer-Policy', 'no-referrer')
    header(res, 'Content-Security-Policy', "default-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'")
    header(res, 'X-Content-Type-Options', 'nosniff')
    try {
      if (req.method === 'GET' && req.headers.host === host) {
        if (req.url === '/xiaomi/login') return start(res)
        if (req.url.startsWith('/xiaomi/callback?')) {
          return await callback(req, res, new URL(req.url, origin).searchParams)
        }
      }
      page(res, 404, 'Đường dẫn không hợp lệ', 'Hãy mở lại từ WristBridge.')
    } catch {
      // Never log codes, tokens, upstream error bodies or device data.
      page(res, 502, 'Không xác nhận được danh sách thiết bị', 'Vui lòng thử lại sau. Chưa có khóa nào được đồng bộ.')
    }
  })
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const { WB_HOST: host, XIAOMI_CLIENT_ID: clientId, XIAOMI_CLIENT_SECRET: clientSecret } = process.env
  createAccountServer({ host, clientId, clientSecret }).listen(8787, '127.0.0.1')
}
