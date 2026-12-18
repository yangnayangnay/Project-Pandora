import test from 'node:test'
import assert from 'node:assert/strict'
import { contractSections, fieldLimit, formPayload, validDates } from '../src/utils/crmForms.js'
test('service records keep membership and ignore legacy business fields',()=>{
 const payload=formPayload('services',{membership_id:4,entitlement_id:7,business_id:8})
 assert.equal(payload.business_id,undefined)
 assert.equal(payload.membership_id,4)
 assert.equal(payload.entitlement_id,7)
})
test('business edit preserves multiple related IDs and revision without leaking detail-only fields',()=>{
 const form={name:'参访',kind:'商业参访',customer_ids:[1,2],participant_ids:[3,4],task_ids:[5],revision:2,can_edit:true,customers:[{name:'客户'}]}
 const payload=formPayload('businesses',form);assert.deepEqual(payload.customer_ids,[1,2]);assert.deepEqual(payload.participant_ids,[3,4]);assert.equal(payload.revision,2);assert.equal(payload.can_edit,undefined);payload.customer_ids.push(9);assert.equal(form.customer_ids.length,2)
})
test('dates and private employee fields cannot become organization changes',()=>{
 assert.equal(validDates({starts_on:'2026-12-01',ends_on:'2026-01-01'}),false)
 assert.equal(validDates({starts_on:'2026-12-01'}),true)
 assert.deepEqual(formPayload('employees',{duties:'接待',business_identity:'资源合伙人',role:'ADMIN'}),{duties:'接待',business_identity:'资源合伙人'})
})
test('contract details and editing share the party and compensation fields',()=>{
 const contract={employee_id:8,name:'劳务协议',party_a_representative:'代表',party_b_name:'受聘人',party_b_gender:'女',
   party_b_id_number:'001',party_b_contact:'010 12345',party_b_address:'联系地址',compensation:'按月支付',
   signed_on:'2026-12-01',starts_on:'2026-12-02',revision:2}
 assert.deepEqual(formPayload('contracts',{...contract,can_edit:true,attachments:[],id_card:'其他来源'}),contract)
 assert.equal(contractSections.flatMap(([,fields])=>fields).filter(([key])=>key==='compensation').length,1)
 assert.equal(fieldLimit('contracts','party_b_id_number'),32)
 assert.equal(fieldLimit('contracts','compensation'),1000)
})
