const dayMs=86400000
const parse=value=>{const text=String(value||'').slice(0,10);if(!/^\d{4}-\d{2}-\d{2}$/.test(text))return NaN;return Date.parse(`${text}T00:00:00Z`)}
const format=stamp=>new Date(stamp).toISOString().slice(0,10)
export function businessOnDay(records,day){const target=parse(day);return (records||[]).filter(row=>{const start=parse(row.starts_on||row.ends_on),end=parse(row.ends_on||row.starts_on);return Number.isFinite(start)&&Number.isFinite(end)&&start<=target&&end>=target})}
export function businessWeeks(records,month){
  const [year,number]=month.split('-').map(Number),first=Date.UTC(year,number-1,1),last=Date.UTC(year,number,0)
  let cursor=first-((new Date(first).getUTCDay()+6)%7)*dayMs
  const weeks=[]
  while(cursor<=last){
    const end=cursor+6*dayMs,lanes=[],segments=[]
    const entries=(records||[]).map(row=>({row,start:parse(row.starts_on||row.ends_on),end:parse(row.ends_on||row.starts_on)})).filter(entry=>Number.isFinite(entry.start)&&Number.isFinite(entry.end)&&entry.end>=entry.start&&entry.start<=end&&entry.end>=cursor).sort((a,b)=>a.start-b.start||b.end-a.end||a.row.id-b.row.id)
    for(const entry of entries){const startCol=Math.max(0,Math.round((entry.start-cursor)/dayMs)),endCol=Math.min(6,Math.round((entry.end-cursor)/dayMs));let lane=lanes.findIndex(previous=>previous<startCol);if(lane<0)lane=lanes.length;lanes[lane]=endCol;segments.push({...entry.row,startCol,endCol,lane,continuesBefore:entry.start<cursor,continuesAfter:entry.end>end})}
    const days=Array.from({length:7},(_,i)=>format(cursor+i*dayMs));weeks.push({key:format(cursor),days,segments,lanes:lanes.length});cursor+=7*dayMs
  }
  return weeks
}
export function filterAssociatedBusinesses(records,{customer,task,from,to}={}){return (records||[]).filter(row=>(!customer||(row.customer_ids||[]).includes(customer))&&(!task||(row.task_ids||[]).includes(task))&&(!from||String(row.ends_on||row.starts_on||'')>=from)&&(!to||String(row.starts_on||row.ends_on||'')<=to))}
