export function contractExpiryLabel(row) {
  switch (row?.expiry_state) {
    case 'EXPIRING': return Number(row.days_remaining) === 0 ? '今日到期' : `即将到期 · 剩余${row.days_remaining}天`
    case 'EXPIRED': return '已到期'
    case 'ACTIVE': return '有效期内'
    default: return row?.ends_on ? '到期状态待同步' : '未登记到期日'
  }
}
export function expiringContractsByEmployee(contracts) {
  const warnings = new Map()
  for (const row of contracts || []) {
    if (row.expiry_state !== 'EXPIRING' || !row.ends_on || !row.employee_id) continue
    const id = String(row.employee_id), previous = warnings.get(id)
    warnings.set(id, { ...(previous && previous.ends_on <= row.ends_on ? previous : row), count: (previous?.count || 0) + 1 })
  }
  return warnings
}
export function contractExpiryTone(row) {
  return row?.expiry_state === 'EXPIRED' ? 'danger' : row?.expiry_state === 'EXPIRING' ? 'warning' : 'info'
}
