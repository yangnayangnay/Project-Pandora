import {test} from 'node:test'
import assert from 'node:assert/strict'
import {employeeOrganization,organizationOptions} from '../src/utils/crmDirectory.js'
test('legacy founder and department head organization respects personnel rules',()=>{
  assert.equal(employeeOrganization({role:'FOUNDER',department_name:'研发部',team_name:'架构组'}),'不设部门 · 不设团队')
  assert.equal(employeeOrganization({role:'DEPT_HEAD',department_name:'产品部',team_name:'设计组'}),'产品部 · 不设团队')
})
test('organization choices exclude legacy non-applicable memberships and cascade departments',()=>{
  const people=[{role:'FOUNDER',department_id:99,department_name:'旧部门',team_id:99,team_name:'旧团队'},{role:'DEPT_HEAD',department_id:1,department_name:'产品部',team_id:98,team_name:'过期团队'},{role:'EMPLOYEE',department_id:1,department_name:'产品部',team_id:1,team_name:'设计组'},{role:'EMPLOYEE',department_id:2,department_name:'研发部',team_id:2,team_name:'架构组'}]
  assert.equal(organizationOptions(people,'department').length,2)
  assert.deepEqual(organizationOptions(people,'team',1),[{id:1,name:'设计组'}])
  assert.equal(organizationOptions(people,'team').length,2)
})
