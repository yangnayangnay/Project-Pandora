import test from 'node:test'
import assert from 'node:assert/strict'
import { formPayload, validDates } from '../src/utils/crmForms.js'
test('business edit preserves multiple related IDs and revision without leaking detail-only fields',()=>{
 const form={name:'参访',kind:'商业参访',customer_ids:[1,2],participant_ids:[3,4],task_ids:[5],revision:2,can_edit:true,customers:[{name:'客户'}]}
 const payload=formPayload('businesses',form);assert.deepEqual(payload.customer_ids,[1,2]);assert.deepEqual(payload.participant_ids,[3,4]);assert.equal(payload.revision,2);assert.equal(payload.can_edit,undefined);payload.customer_ids.push(9);assert.equal(form.customer_ids.length,2)
})
test('dates and private employee fields cannot become organization changes',()=>{
 assert.equal(validDates({starts_on:'2026-12-01',ends_on:'2026-01-01'}),false)
 assert.equal(validDates({starts_on:'2026-12-01'}),true)
 assert.deepEqual(formPayload('employees',{duties:'接待',business_identity:'资源合伙人',role:'ADMIN'}),{duties:'接待',business_identity:'资源合伙人'})
})
