import test from 'node:test'
import assert from 'node:assert/strict'
import {isWebRole} from '../src/utils/auth.js'
import {birthday,birthdayWindow,followDraft,followPayload,money,nowInShanghai} from '../src/utils/customerArchive.js'
import {formPayload} from '../src/utils/crmForms.js'
test('calendar-aware mobile birthdays remain lunar and survive web payloads',()=>{
  const row={can_contact:true,birthday:'2024-02-10',birthday_calendar:'LUNAR',birthday_basis:'SOLAR'}
  assert.equal(birthday(row),'农历 2024年1月1日')
  assert.equal(birthdayWindow(new Date('2026-02-16T00:00Z'))(row),'农历 2024年1月1日 · 还有 1 天')
  assert.equal(formPayload('customers',row).birthday_basis,'SOLAR')
  assert.equal(birthday({...row,birthday:'2023-03-22'}),'农历 2023年闰2月1日')
  assert.equal(birthday({...row,birthday:'2024-04-08'}),'农历 2024年2月30日')
})

test('web sign-in is restricted to administrators',()=>{
  assert.equal(isWebRole('ADMIN'),true)
  for(const role of ['FOUNDER','DEPT_HEAD','TEAM_LEADER','EMPLOYEE',null]) assert.equal(isWebRole(role),false)
})
test('Shanghai date bounds and the lunar new year use the original date and calendar',()=>{
  const date=new Date('2026-02-01T16:01Z')
  assert.equal(nowInShanghai(date),'2026-02-02T00:01')
  const show=birthdayWindow(date)
  const entry={can_contact:true,birthday:'1990-01-01',birthday_calendar:'LUNAR'}
  assert.equal(show(entry),'农历 1990-01-01 · 还有 15 天')
  assert.equal(show({...entry,can_contact:false}),'')
  assert.equal(show({...entry,birthday:'1990-02-18',birthday_calendar:'GREGORIAN'}),'')
  assert.equal(show({...entry,birthday:'1990-02-02',birthday_calendar:'GREGORIAN'}),'阳历 1990-02-02 · 今天生日')
  assert.equal(show({can_contact:true}),'')
})
test('reminder is optional, new days use the last minute and original times survive edits',()=>{
  const old={next_at:'2026-12-21T12:01',revision:2}
  assert.equal(followPayload({},old).next_at,null)
  assert.equal(followPayload({next_at:'2026-12-21'},old).next_at,old.next_at)
  assert.equal(followPayload({next_at:'2026-12-20'}).next_at,'2026-12-20T23:59')
  assert.equal(money(0),'¥0.00')
  assert.equal(money(null),'—')
})
test('profile edit includes all customer fields and excludes private detail collections',()=>{
  const fields={name:'客户',wechat:'微信',company:'单位',preferences:'偏好',city:'城市',referrer:'介绍人',
    owner_id:null,collaborator_ids:[2],birthday_calendar:'LUNAR',birthday:'1980-01-01',revision:7}
  assert.deepEqual(formPayload('customers',{...fields,orders:[{}],contacts:[{}],can_delete:true}),fields)
})

test('callback content starts from just the selected action and accepts edits',()=>{
  const now='2026-12-21T13:00'
  const plan={id:2,channel:'电话沟通',content:'上次沟通',next_action:'核对地址\n确认时间',next_at:'2026-12-25T23:59',contact_id:3}
  const draft=followDraft(plan,true,now)
  assert.deepEqual(draft,{occurred_at:now,channel:'电话沟通',contact_id:3,content:plan.next_action})
  draft.content='客户已确认'
  assert.equal(followPayload(draft,{revision:1}).content,'客户已确认')
  assert.equal(plan.next_action,'核对地址\n确认时间')
  assert.equal(followDraft(plan,false,now).content,'上次沟通')
  assert.deepEqual(followDraft(null,false,now),{occurred_at:now})
  for(const next_action of [undefined,null,'']) assert.equal(followDraft({...plan,next_action},true,now).content,'')
})
