import { validIdCard, validRealName } from './accountCreation.js'
import { fieldLimit } from './crmForms.js'

const labels = {
  party_a_name: '甲方名称|甲方(?:[（(](?:用工单位|用人单位|委托方)[）)])?',
  party_a_representative: '法定代表人或主要负责人|法定代表人(?:或负责人)?|主要负责人',
  party_b_name: '乙方姓名|乙方(?:[（(](?:劳动者|受托方)[）)])?|姓名',
  party_b_gender: '性别',
  party_b_id_number: '公民身份号码|身份证号码|身份证号|证件号码',
  party_b_contact: '乙方联系方式|联系方式|联系电话|手机号码|手机号',
  party_b_address: '乙方住址|联系地址|住址',
  starts_on: '协议生效日期|生效日期|起始日期|开始日期',
  ends_on: '协议终止日期|终止日期|结束日期|到期日期',
  signed_on: '签署日期|签订日期|签字日期',
  duties: '约定职责|岗位职责|劳务内容|工作内容',
  compensation: '劳务报酬|劳动报酬|薪资|工资',
  notes: '合同说明|其他约定'
}
const allLabels = Object.values(labels).map(value => `(?:${value})`).join('|')
const datePattern = /(?<!\d)(\d{4})\s*(?:年|[./-])\s*(\d{1,2})\s*(?:月|[./-])\s*(\d{1,2})(?:日|号)?(?!\d)/g
const unique = list => [...new Set(list)]

function dates(text) {
  return [...text.matchAll(datePattern)].flatMap(([, year, month, day]) => {
    const date = new Date(Date.UTC(Number(year), Number(month) - 1, Number(day)))
    return date.getUTCFullYear() === Number(year) && date.getUTCMonth() + 1 === Number(month) && date.getUTCDate() === Number(day)
      ? [date.toISOString().slice(0, 10)] : []
  })
}

export function extractContractFields(raw) {
  const lines = raw.normalize('NFKC').replace(/\r\n?/g, '\n')
    .replace(new RegExp(`[ \\t]+(?=(?:${allLabels})[ \\t]*[:;])`, 'g'), '\n')
    .replace(/([\p{Script=Han}])[ \t]+(?=[\p{Script=Han}:;])/gu, '$1')
    .split('\n')
  const fields = {}
  const title = lines.map(line => line.trim()).find(line => /^(?:[《〈])?[\p{Script=Han}]{0,22}(?:协议书?|合同书?)(?:[》〉])?$/u.test(line))
  if (title) fields.name = title.replace(/[《〈》〉]/g, '')

  for (const [field, label] of Object.entries(labels)) {
    const separator = field === 'compensation' ? '[:;,]' : '[:;]'
    const tagged = new RegExp(`^\\s*(?:${label})\\s*${separator}\\s*(.*)$`)
    const matches = unique(lines.flatMap(line => {
      const value = line.match(tagged)?.[1]?.trim()
      return value && /[\p{L}\p{N}]/u.test(value) && value.length <= fieldLimit('contracts', field) ? [value] : []
    }))
    const candidates = field.endsWith('_on') ? unique(matches.flatMap(dates)) : matches
    if (candidates.length === 1) fields[field] = candidates[0]
  }

  for (const line of lines) {
    const range = dates(line)
    if (range.length === 2 && /(?:自|期限|有效期)/.test(line) && /(?:至|到)/.test(line) && range[0] <= range[1]) {
      fields.starts_on ??= range[0]
      fields.ends_on ??= range[1]
      break
    }
  }
  if (fields.party_b_name && !validRealName(fields.party_b_name)) delete fields.party_b_name
  if (fields.party_b_id_number) {
    const id = fields.party_b_id_number.replace(/\s/g, '').toUpperCase()
    if (validIdCard(id)) fields.party_b_id_number = id
    else delete fields.party_b_id_number
  }
  return fields
}
