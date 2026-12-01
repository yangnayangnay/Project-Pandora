import {test} from 'node:test'
import assert from 'node:assert/strict'
import {businessColor,businessColors} from '../src/utils/crmBusinessTypes.js'
test('calendar and editing use the same configured type palette, including inactive history',()=>{
  const types=[{id:1,name:'企业交流',color_index:3,enabled:0}]
  assert.equal(businessColor(types,'企业交流'),businessColors[3])
  assert.equal(businessColor([{...types[0],name:'企业参访'}],'企业参访'),businessColors[3])
  assert.equal(businessColor(types,'未知类型'),businessColors[0])
})
