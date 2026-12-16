import { createAccountServer } from './xiaomi.mjs'
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { get } from 'node:http'
import { once } from 'node:events'

const config = { host: 'login.example.org', clientId: '12345', clientSecret: 'dummy-secret' }
const deviceList = { data: { bindList: [
  { bindInfo: { deviceName: 'private-watch-name', deviceCate: 5, deviceId: 'private-watch-id' } },
  { bindInfo: { deviceName: 'private-band-name', deviceCate: 6 } }
] }, code: 0 }
const tokens = { access_token: 'dummy-access', mac_key: 'dummy-mac', refresh_token: 'dummy-refresh', scope: '200012' }

async function setup(t, token = tokens, devices = deviceList) {
  let time = 1_800_000_000_000
  const requests = []
  const server = createAccountServer(config, async (url, options) => {
    requests.push({ url, ...options })
    if (requests.length === 1) return new Response('&&&START&&&' + JSON.stringify(token))
    return new Response(JSON.stringify(devices))
  }, () => time)
  server.listen(0, '127.0.0.1')
  await once(server, 'listening')
  t.after(() => server.close())
  const read = (path, cookie = '', host = config.host) => new Promise((resolve, reject) => {
    get({ hostname: '127.0.0.1', port: server.address().port, path, headers: { host, cookie } }, async res => {
      let body = ''
      for await (const chunk of res) body += chunk
      resolve({ status: res.statusCode, body, headers: res.headers })
    }).on('error', reject)
  })
  const start = await read('/xiaomi/login')
  assert.equal(start.status, 303)
  const redirect = new URL(start.headers.location)
  const state = redirect.searchParams.get('state')
  const path = '/xiaomi/callback?state=' + state
  const cookie = start.headers['set-cookie'][0].split(';')[0]
  const finish = (suffix = '&code=dummy-code') => read(path + suffix, cookie)
  return { read, start, redirect, state, cookie, path, finish, requests, expire: () => { time += 300_000 } }
}

test('no default app, insecure host, or secret in the application', () => {
  for (const bad of [{}, { ...config, host: 'user@evil.example' }, { ...config, clientSecret: '' },
    { ...config, clientId: 'unknown' }, { ...config, host: 'http://login.example.org' }]) {
    assert.throws(() => createAccountServer(bad))
  }
})

test('explicit permission, minimal read-only GET, no tokens or IDs in browser results', async t => {
  const { redirect, start, state, finish, requests } = await setup(t)
  assert.equal(redirect.origin + redirect.pathname, 'https://account.xiaomi.com/oauth2/authorize')
  assert.match(state, /^[\w-]{43}$/)
  assert.match(start.headers['set-cookie'][0], /^__Host-wb-login=[\w-]{43}; Secure; HttpOnly; Path=\/; SameSite=Lax;/)
  assert.ok(!start.headers['set-cookie'][0].includes(state))
  assert.deepEqual(Object.fromEntries(redirect.searchParams), {
    client_id: config.clientId, redirect_uri: 'https://login.example.org/xiaomi/callback', pt: '0',
    response_type: 'code', scope: '200012', scope_provider: 'healthkit', skip_confirm: 'false', state
  })
  const res = await finish()
  assert.equal(res.status, 200)
  assert.match(res.body, /đồng hồ 1, vòng đeo tay 1/)
  assert.match(res.body, /không cấp AuthKey/)
  assert.doesNotMatch(JSON.stringify(res), /private-|dummy-/)
  assert.equal(res.headers['referrer-policy'], 'no-referrer')
  assert.equal(res.headers['cache-control'], 'no-store')
  assert.equal(requests.length, 2)
  const [grant, list] = requests
  assert.equal(grant.url, 'https://account.xiaomi.com/oauth2/token')
  assert.equal(grant.method, 'POST')
  assert.deepEqual(Object.fromEntries(grant.body), {
    code: 'dummy-code', client_secret: config.clientSecret, client_id: config.clientId,
    redirect_uri: redirect.searchParams.get('redirect_uri'), grant_type: 'authorization_code'
  })
  assert.ok(requests.every(req => req.redirect === 'error' && req.signal))
  assert.equal(list.url, 'https://hlthopen.io.mi.com/healthkit/deviceList')
  assert.equal(list.method, 'GET')
  assert.equal(list.headers.Authorization, 'Bearer dummy-access')
  assert.equal(list.headers['X-Client-ID'], config.clientId)
  const nonce = Buffer.from(list.headers['X-Client-Nonce'], 'base64url')
  assert.equal(nonce.length, 12)
  assert.equal(nonce.readUInt32BE(8), 30_000_000)
  assert.equal((await finish()).status, 400)
  assert.equal(requests.length, 2)
})

test('browser binding, wrong host, duplicate state, expiry and cancellation do not exchange codes', async t => {
  const { read, cookie, path, state, expire, finish, requests } = await setup(t)
  assert.equal((await read(path + '&code=test', cookie, 'other.example')).status, 404)
  assert.equal((await read(path + '&code=test')).status, 400)
  assert.equal((await read(path + '&code=test', cookie + '; ' + cookie)).status, 400)
  assert.equal((await read(path + 'x&code=test', cookie)).status, 400)
  assert.equal((await finish('&state=' + state + '&code=test')).status, 400)
  expire()
  assert.equal((await finish()).status, 400)
  assert.equal(requests.length, 0)
  for (const suffix of ['&error=access_denied&code=test', '&code=a&code=b', '&code=']) {
    const session = await setup(t)
    assert.equal((await session.finish(suffix)).status, 400)
    assert.equal((await session.finish()).status, 400)
    assert.equal(session.requests.length, 0)
  }
})

test('unexpected scopes and invalid tokens never cause a device query', async t => {
  for (const invalid of [{ ...tokens, scope: '200012 200018' }, { ...tokens, scope: '200018' }, { scope: '200012' }]) {
    const { finish, requests } = await setup(t, invalid)
    assert.equal((await finish()).status, 403)
    assert.equal(requests.length, 1)
  }
})

test('a device list error cannot be mistaken for a successful sign-in or key update', async t => {
  for (const bad of [{...deviceList, code: 5}, { error: 'dummy-error' }, { bindList: [null] }]) {
    const res = await (await setup(t, tokens, bad)).finish()
    assert.equal(res.status, 502)
    assert.doesNotMatch(res.body, /dummy-|Đã đăng nhập/)
  }
  const empty = await (await setup(t, tokens, { bindList: [] })).finish()
  assert.equal(empty.status, 200)
  assert.match(empty.body, /đồng hồ 0/)
})
