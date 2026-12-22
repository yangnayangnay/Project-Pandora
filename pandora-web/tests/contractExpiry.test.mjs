import { test } from 'node:test'
import assert from 'node:assert/strict'
import { contractExpiryLabel,contractExpiryTone,expiringContractsByEmployee } from '../src/utils/contractExpiry.js'
test('contract state comes from the server and keeps calendar-month day counts',()=>{
  assert.equal(contractExpiryLabel({expiry_state:'EXPIRING',days_remaining:0}),'今日到期')
  assert.equal(contractExpiryLabel({expiry_state:'EXPIRING',days_remaining:31}),'即将到期 · 剩余31天')
  assert.equal(contractExpiryLabel({expiry_state:'ACTIVE'}),'有效期内')
  assert.equal(contractExpiryLabel({expiry_state:'EXPIRED'}),'已到期')
  assert.equal(contractExpiryLabel({}),'未登记到期日')
  assert.equal(contractExpiryTone({expiry_state:'EXPIRING'}),'warning')
  assert.equal(contractExpiryTone({expiry_state:'EXPIRED'}),'danger')
})
test('dated legacy responses never claim the deadline was not registered',()=>{
  assert.equal(contractExpiryLabel({ends_on:'2027-01-06'}),'到期状态待同步')
})
test('personnel warnings group by employee, select nearest expiry and disappear after extension',()=>{
  const rows=[{id:1,employee_id:2,expiry_state:'EXPIRING',ends_on:'2027-01-10'},
    {id:2,employee_id:2,expiry_state:'EXPIRING',ends_on:'2027-01-06'},
    {id:3,employee_id:3,expiry_state:'ACTIVE',ends_on:'2028-01-06'}]
  const result=expiringContractsByEmployee(rows)
  assert.equal(result.size,1);assert.equal(result.get('2').id,2);assert.equal(result.get('2').count,2)
  assert.equal(expiringContractsByEmployee(rows.map(r=>({...r,expiry_state:'ACTIVE'}))).size,0)
})
