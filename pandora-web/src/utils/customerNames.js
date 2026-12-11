import { pinyin } from 'pinyin-pro'

const nameOrder = new Intl.Collator('zh-Hans-CN', { sensitivity: 'base', numeric: true })

export function alphabeticalCustomers(customers) {
  return customers.map(customer => {
    const name = customer.name.trim().normalize('NFKC')
    const initial = pinyin(name, { pattern: 'first', toneType: 'none', type: 'array' })[0]?.[0]?.toUpperCase() || ''
    return { customer, name, initial: /^[A-Z]$/.test(initial) ? initial : '#' }
  }).sort((a, b) =>
    (a.initial === '#' ? 91 : a.initial.charCodeAt(0)) - (b.initial === '#' ? 91 : b.initial.charCodeAt(0)) ||
    nameOrder.compare(a.name, b.name) || a.customer.id - b.customer.id
  ).map(({ customer, initial }) => ({ ...customer, initial }))
}
