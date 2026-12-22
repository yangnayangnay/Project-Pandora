import fs from 'node:fs'
import assert from 'node:assert/strict'
const port=9247,origin='http://127.0.0.1:3047'
const version=await(await fetch(`http://127.0.0.1:${port}/json/version`)).json()
const socket=new WebSocket(version.webSocketDebuggerUrl)
await new Promise((r,j)=>{socket.onopen=r;socket.onerror=j})
let seq=0,session,target
const pending=new Map(),failures=[],checks=[]
let record={id:1,employee_id:2,employee_name:'合同验证员工',name:'劳动合同',ends_on:'2027-01-18',expiry_state:'EXPIRING',days_remaining:27,revision:0,can_edit:true,attachments:[]}
const other={id:2,employee_id:3,employee_name:'其他员工',name:'其他合同',ends_on:'2027-05-18',expiry_state:'ACTIVE',revision:0}
const send=(method,params={},sid=session)=>new Promise((r,j)=>{const id=++seq;pending.set(id,{r,j});socket.send(JSON.stringify({id,method,params,...(sid?{sessionId:sid}:{})}))})
socket.onmessage=async({data})=>{const message=JSON.parse(data);if(message.id){const job=pending.get(message.id);pending.delete(message.id);if(job)message.error?job.j(Error(JSON.stringify(message.error))):job.r(message.result);return}
 if(message.method==='Runtime.exceptionThrown')failures.push(message.params.exceptionDetails.text)
 if(message.method==='Fetch.requestPaused')try{
  const path=new URL(message.params.request.url).pathname
  let body
  if(path==='/api/user/directory')body=[{id:2,real_name:'合同验证员工',username:'000002',role:'EMPLOYEE',approval_status:'APPROVED'},{id:3,real_name:'其他员工',username:'000003',role:'EMPLOYEE',approval_status:'APPROVED'}]
  else if(path==='/api/user/directory/options')body={departments:[],teams:[]}
  else if(path==='/api/crm/meta')body={can_grant:true,can_create:false,people:[{id:2,real_name:'合同验证员工',role:'EMPLOYEE'}]}
  else if(path==='/api/crm/contracts')body=[record,other]
  else if(path==='/api/crm/contracts/1')body=record
  else if(path==='/api/user/me')body={id:1,username:'admin',real_name:'界面验证管理员',role:'ADMIN'}
  else body=[]
  await send('Fetch.fulfillRequest',{requestId:message.params.requestId,responseCode:200,responseHeaders:[{name:'Content-Type',value:'application/json'}],body:Buffer.from(JSON.stringify({code:200,data:body})).toString('base64')})
 }catch(error){failures.push(error.message)}
}
const pause=ms=>new Promise(r=>setTimeout(r,ms))
async function evaluate(expression){const r=await send('Runtime.evaluate',{expression,returnByValue:true,awaitPromise:true});if(r.exceptionDetails)throw Error(JSON.stringify(r.exceptionDetails));return r.result.value}
async function until(expression){for(let i=0;i<80;i++){if(await evaluate(expression))return;await pause(200)}throw Error('Timed out: '+expression)}
try{
 target=(await send('Target.createTarget',{url:'about:blank'},null)).targetId;session=(await send('Target.attachToTarget',{targetId:target,flatten:true},null)).sessionId
 await send('Runtime.enable');await send('Page.enable');await send('Fetch.enable',{patterns:[{urlPattern:origin+'/api/*'}]})
 const token='test.'+Buffer.from(JSON.stringify({role:'ADMIN',exp:Math.floor(Date.now()/1000)+3600})).toString('base64')+'.test'
 await send('Page.addScriptToEvaluateOnNewDocument',{source:`sessionStorage.setItem('pandora_token',${JSON.stringify(token)});sessionStorage.setItem('pandora_user',JSON.stringify({id:1,username:'admin',role:'ADMIN'}))`})
 await send('Emulation.setDeviceMetricsOverride',{width:1440,height:1000,deviceScaleFactor:1,mobile:false})
 await send('Page.navigate',{url:origin+'/user/archives?employee=2'})
 await until(`document.querySelector('.el-table__body')?.textContent.includes('合同')`)
 assert.equal(await evaluate(`document.querySelectorAll('.crm-page .el-tabs__item').length`),0);checks.push('合同入口不显示员工标签')
 assert.equal(await evaluate(`document.querySelectorAll('.el-table__body tbody tr').length`),1);checks.push('员工上下文仅展示该员工合同')
 assert.ok(await evaluate(`document.querySelector('.crm-page').textContent.includes('即将到期 · 剩余27天')`));checks.push('列表临期状态中文显示')
 await evaluate(`document.querySelector('.el-table__body tbody tr').click()`)
 await until(`document.querySelector('.el-drawer')?.textContent.includes('合同')`)
 await until(`document.querySelector('.el-drawer .el-alert')?.textContent.includes('即将到期')`)
 checks.push('合同详情展示临期提醒')
 record={...record,name:'另一端更新后的合同',ends_on:'2027-05-18',expiry_state:'ACTIVE',days_remaining:147,revision:1}
 await evaluate(`window.dispatchEvent(new Event('focus'))`)
 await until(`document.querySelector('.el-drawer')?.textContent.includes('另一端更新后的合同')`)
 assert.ok(await evaluate(`document.querySelector('.el-drawer .el-alert')?.textContent.includes('有效期内')`));checks.push('重新聚焦同步另一端修订与到期状态')
 record={...record,name:'定时同步后的合同',revision:2}
 await until(`document.querySelector('.el-drawer')?.textContent.includes('定时同步后的合同')`)
 checks.push('前台定时同步另一端合同修改')
 record={...record,expiry_state:'EXPIRING',ends_on:'2027-01-06',days_remaining:15}
 await send('Page.navigate',{url:origin+'/user'})
 await until(`document.querySelector('.directory-card')?.textContent.includes('合同临期')`)
 assert.ok(await evaluate(`document.querySelector('.contract-expiring-name')?.textContent.includes('合同验证员工')`));checks.push('人员总表临期姓名醒目并有中文标记')
 record={...record,expiry_state:'ACTIVE'}
 await evaluate(`window.dispatchEvent(new Event('focus'))`)
 await until(`document.querySelectorAll('.contract-expiry-badge').length===0`);checks.push('延期后人员总表撤回临期警示')
 record={...record,expiry_state:'EXPIRING'}
 await evaluate(`window.dispatchEvent(new Event('focus'))`)
 await until(`document.querySelectorAll('.contract-expiry-badge').length===1`)
 await evaluate(`document.querySelector('.contract-expiry-badge').click()`)
 await until(`location.pathname==='/user/archives'&&location.search.includes('employee=2')&&document.querySelector('.el-table__body')?.textContent.includes('合同')`)
 checks.push('临期警示直接打开该员工合同')
 await evaluate(`document.querySelector('.el-table__body tbody tr').click()`)
 await until(`document.querySelector('.el-drawer')?.textContent.includes('合同')`)
 await evaluate(`[...document.querySelectorAll('.el-drawer button')].find(e=>e.textContent.includes('编辑资料')).click()`)
 await until(`document.querySelector('.el-dialog input')`)
 await evaluate(`(()=>{const e=document.querySelector('.el-dialog input');Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set.call(e,'未保存草稿');e.dispatchEvent(new Event('input',{bubbles:true}))})()`)
 record={...record,name:'后续远端修改',revision:3}
 await evaluate(`window.dispatchEvent(new Event('focus'))`);await pause(400)
 assert.equal(await evaluate(`document.querySelector('.el-dialog input').value`),'未保存草稿');checks.push('同步保留未保存草稿')
 assert.deepEqual(failures,[])
 fs.writeFileSync('D:/panduola/.build-temp/contract-repair-browser-result.json',JSON.stringify({passed:true,mode:'真实浏览器，隔离的接口数据桩；非云端数据验收',checks,failures},null,2))
 console.log(JSON.stringify({checks,failures}))
}finally{if(target)await send('Target.closeTarget',{targetId:target},null);socket.close()}
