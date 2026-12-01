export const employeeRoles={FOUNDER:'创始人',DEPT_HEAD:'部门负责人',TEAM_LEADER:'团队负责人',EMPLOYEE:'员工'}
export function employeeOrganization(person){
  if(person.role==='FOUNDER')return '不设部门 · 不设团队'
  return `${person.department_name||'待配置部门'} · ${person.role==='DEPT_HEAD'?'不设团队':person.team_name||'待配置团队'}`
}
export function organizationOptions(people,kind,department){
  const entries=new Map()
  for(const person of people||[]){
    if(['ADMIN','FOUNDER'].includes(person.role)||(kind==='team'&&person.role==='DEPT_HEAD'))continue
    if(kind==='team'&&department&&person.department_id!==department)continue
    if(person[`${kind}_id`]&&person[`${kind}_name`])entries.set(person[`${kind}_id`],{id:person[`${kind}_id`],name:person[`${kind}_name`]})
  }
  return [...entries.values()].sort((a,b)=>a.name.localeCompare(b.name,'zh-CN'))
}
