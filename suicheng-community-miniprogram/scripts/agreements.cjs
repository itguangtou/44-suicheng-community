const assert = require('node:assert/strict')
const fs = require('node:fs')
const ts = require('typescript')
const dir = 'subpackages/community_pkg/agreements/'
let page, component, navigation, loginCount = 0, exported
const wx = {
  pageScrollTo() {},
  navigateTo(options) { navigation = options },
  showToast() {},
  login({ success }) { loginCount++; success({ code: 'test' }) },
  env: { USER_DATA_PATH: '/test' },
  getFileSystemManager: () => ({ writeFile: options => { exported = options.data } }),
}
function load(name, deps = {}) {
  const source = fs.readFileSync('miniprogram/' + name + '.ts', 'utf8')
  const js = ts.transpileModule(source, {
    compilerOptions: { target: ts.ScriptTarget.ES2020, module: ts.ModuleKind.CommonJS },
  }).outputText
  const output = {}
  new Function('wx', 'require', 'exports', 'Page', 'Component', 'getCurrentPages', js)(
    wx, key => deps[key], output, p => { page = p }, c => { component = c }, () => [page],
  )
  return output
}
const content = load(dir + 'content')
function open(query) {
  load(dir + 'agreements', { './content': content })
  page.setData = changes => Object.assign(page.data, changes)
  page.onLoad(query)
}
async function test() {
  const userStore = {
    get isLoggedIn() { return Boolean(this.token) },
    setSession(token, info) { this.token = token; this.userInfo = info },
    updateUserInfo(info) { this.userInfo = info },
  }
  const agreements = load('utils/agreements')
  const requests = []
  const { authApi } = load('api/modules/auth', {
    '../../store/userStore': { userStore },
    '../request': { request: async options => {
      requests.push(options)
      return options.url === '/auth/wx-login' ? { token: 'test', mpUser: { id: 1 } } : { id: 1, profileCompleted: true, ...options.data }
    }, uploadFile: async () => ({ url: '/avatar' }), resolveMediaUrl: () => '' },
  })
  open({ tab: 'privacy' })
  assert.equal(page.data.active, 1)
  page.search({ detail: { value: '血压' } })
  assert.ok(page.data.document.sections.length > 0 && page.data.document.sections.length < content.privacy.sections.length)
  page.exportText()
  for (const s of content.privacy.sections) assert.ok(exported.includes(s.text))
  page.select({ currentTarget: { dataset: { index: 0 } } })
  assert.equal(page.data.keyword, '')
  assert.equal(page.data.document.title, content.terms.title)
  assert.equal(await authApi.wxLogin(true), null)
  assert.equal(page.data.showAuthModal, undefined)
  assert.equal(await authApi.ensureLogin(), false)
  assert.equal(loginCount, 0)
  assert.equal(navigation, undefined)
  load('components/business/onboarding-modal/onboarding-modal', {
    '../../../utils/agreements': agreements,
    '../../../api/modules/auth': { authApi },
    '../../../store/userStore': { userStore },
  })
  const events = []
  const modal = { ...component.methods, data: component.data,
    setData(changes) { Object.assign(this.data, changes) },
    triggerEvent(name) { events.push(name) },
  }
  modal.syncFromStore()
  assert.equal(modal.data.agreedTerms, false)
  modal.onClose()
  assert.deepEqual(events, ['close'])
  modal.syncFromStore()
  modal.onNickInput({ detail: { value: '小城' } })
  for (const [method, tab] of [['showTerms','terms'], ['showPrivacy','privacy']]) {
    modal[method]()
    assert.equal(navigation.url, '/' + dir + 'agreements?tab=' + tab)
    assert.equal(modal.data.nickname, '小城')
    assert.equal(modal.data.agreedTerms, false)
  }
  await modal.submit()
  assert.equal(loginCount, 0)
  assert.equal(requests.length, 0)
  modal.toggleAgree()
  await modal.submit()
  assert.equal(loginCount, 0)
  modal.onChooseAvatar({ detail: { avatarUrl: '/tmp/avatar' } })
  await modal.submit()
  assert.equal(loginCount, 1)
  assert.equal(requests[0].data.existingOnly, false)
  assert.equal(requests[1].onboardingToken, 'test')
  assert.deepEqual(events, ['close','completed'])
  assert.equal(requests[1].data.agreedTerms, true)
  assert.equal(requests[1].data.nickname, '小城')
  modal.syncFromStore()
  assert.equal(modal.data.agreedTerms, true)
  assert.equal(modal.data.loggingIn, false)
  modal.toggleAgree()
  await modal.submit()
  assert.equal(requests.length, 2)
  console.log('协议搜索、全文导出、个人资料、勾选校验、协议链接及登录模拟测试通过')
}
if (process.argv.includes('--release')) {
  const p = content.publication
  const pending = Object.keys(p).filter(k => !p[k] || /模拟|待发布|待核实|0000-0000000|example\.invalid/.test(String(p[k])))
    .filter(k => k !== 'draft')
  if (p.draft !== false) pending.push('draft')
  if (pending.length) {
    console.error('协议暂不可发布，请核实字段', pending.join(', '))
    process.exitCode = 1
  } else console.log('未发现已知占位数据，请继续完成人工提审检查')
} else test().catch(error => { console.error(error); process.exitCode = 1 })
