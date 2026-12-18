import test from 'node:test'
import assert from 'node:assert/strict'
import { extractContractFields } from '../src/utils/contractFields.js'

test('reads the agreement field labels, OCR spacing and distinct signature date', () => {
  assert.deepEqual(extractContractFields(`劳 务 协 议
甲方名称：样例公司
法定代表人或主要负责人：李玲
乙方姓名：王 小 文   性别：女
公民身份号码：１１０１０１ １９９００１０１００１５
联系方式：13800001234
住址：样例路20号
协议自 2026 年 12 月 12 日起至 2027 年 12 月 11 日止
约定职责：按项目计划提供支持。
劳务 报酬 ;人民币 5,000 元/月，次月支付。
签署日期：2026年12月10日`), {
    name: '劳务协议',
    party_a_name: '样例公司',
    party_a_representative: '李玲',
    party_b_name: '王小文',
    party_b_gender: '女',
    party_b_id_number: '110101199001010015',
    party_b_contact: '13800001234',
    party_b_address: '样例路20号',
    starts_on: '2026-12-12',
    ends_on: '2027-12-11',
    duties: '按项目计划提供支持。',
    compensation: '人民币 5,000 元/月,次月支付。',
    signed_on: '2026-12-10'
  })
})

test('leaves incomplete identity, imprecise dates and conflicting signature dates for review', () => {
  assert.deepEqual(extractContractFields(`公民身份号码：110101199001010016
生效日期：2026年12月
终止日期：2027年02月31日
签署日期：2026-12-09
签署日期：2026-12-10
劳务报酬：_________`), {})
})

test('reads compensation when a scan mistakes the label separator for a comma', () => {
  assert.deepEqual(extractContractFields('第 三 条 劳务 报酬\n劳务 报酬 ， 人民币 5000 元/月。'), {
    compensation: '人民币 5000 元/月。'
  })
})
