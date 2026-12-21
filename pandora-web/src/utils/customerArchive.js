const zone = 'Asia/Shanghai'
const localDate = new Intl.DateTimeFormat('sv-SE', {
  timeZone:zone, year:'numeric', month:'2-digit', day:'2-digit', hour:'2-digit', minute:'2-digit'
})
export const nowInShanghai = (date=new Date()) => localDate.format(date).replace(' ','T')
export const dateLabel = value => value?.slice(0,10) || '—'
export const customerPeople = row => row.responsible_people?.map(p=>p.name).join('、') || '未分配'
export const money = value => value == null || value === '' ? '—' : '¥'+Number(value).toFixed(2)
const lunarParts = value => Object.fromEntries(new Intl.DateTimeFormat('en-u-ca-chinese',{
  timeZone:zone,year:'numeric',month:'numeric',day:'numeric'
}).formatToParts(new Date(value.slice(0,10)+'T12:00:00+08:00')).map(p=>[p.type,p.value]))
const lunarStored = row => row.birthday_calendar==='LUNAR' && row.birthday_basis==='SOLAR'
export const birthday = row => {
  if(!row.birthday)return '—'
  if(lunarStored(row)){
    const parts=lunarParts(row.birthday)
    const month=parseInt(parts.month,10)
    return '农历 '+parts.relatedYear+'年'+(/bis/i.test(parts.month)?'闰':'')+month+'月'+parts.day+'日'
  }
  return (row.birthday_calendar==='LUNAR'?'农历 ':'阳历 ')+dateLabel(row.birthday)
}

export function birthdayWindow(now=new Date()) {
  const start = Date.parse(nowInShanghai(now).slice(0,10)+'T00:00:00+08:00')
  const lunar = new Intl.DateTimeFormat('en-u-ca-chinese',{timeZone:zone,month:'numeric',day:'numeric'})
  const days = new Map()
  for (let offset=0; offset<=15; offset++) {
    const date = new Date(start+offset*86400000)
    days.set('GREGORIAN'+nowInShanghai(date).slice(5,10),offset)
    const parts = Object.fromEntries(lunar.formatToParts(date).map(p=>[p.type,p.value]))
    if (lunar.resolvedOptions().calendar==='chinese' && /^\d+$/.test(parts.month)) {
      days.set('LUNAR'+parts.month.padStart(2,'0')+'-'+parts.day.padStart(2,'0'),offset)
    }
  }
  return row => {
    if (!row.can_contact || !row.birthday) return ''
    const parts=lunarStored(row)?lunarParts(row.birthday):null
    const monthDay=parts?String(parseInt(parts.month,10)).padStart(2,'0')+'-'+parts.day.padStart(2,'0'):row.birthday.slice(5,10)
    const remaining = days.get((row.birthday_calendar || 'GREGORIAN')+monthDay)
    if (remaining == null) return ''
    return birthday(row)+(remaining===0?' · 今天生日':' · 还有 '+remaining+' 天')
  }
}

export function followDraft(row,complete,now) {
  if(row&&!complete) return {...row,next_at:row.next_at?.slice(0,10)}
  if(!complete) return {occurred_at:now}
  return {occurred_at:now,channel:row.channel,contact_id:row.contact_id,content:row.next_action||''}
}

export function followPayload(form,previous) {
  const {occurred_at,channel,contact_id,content,outcome,next_action,next_at} = form
  if(previous?.done_at) return {occurred_at,channel,contact_id,content,outcome,revision:previous.revision}
  const day = next_at?.slice(0,10)
  const same = day && day===previous?.next_at?.slice(0,10)
  return {occurred_at,channel,contact_id,content,outcome,next_action,
    next_at:day ? (same ? previous.next_at : day+'T23:59') : null,
    revision:previous?.revision}
}
