<template>
  <section class="business-calendar" aria-label="业务月历">
    <div class="calendar-navigation"><el-button aria-label="上个月" @click="shift(-1)"><el-icon><ArrowLeft/></el-icon></el-button><strong>{{ title }}</strong><el-button @click="today">今天</el-button><el-button aria-label="下个月" @click="shift(1)"><el-icon><ArrowRight/></el-icon></el-button></div>
    <div class="weekdays"><span v-for="day in ['一','二','三','四','五','六','日']" :key="day">{{ day }}</span></div>
    <div v-for="week in weeks" :key="week.key" class="calendar-week" :style="{gridTemplateRows:`40px repeat(${Math.min(3,week.lanes)},32px) 30px`}">
      <button v-for="(day,index) in week.days" :key="day" class="date-button" :class="{selected:day===selectedDay,other:!day.startsWith(month)}" :style="{gridColumn:index+1,gridRow:1}" type="button" :aria-pressed="day===selectedDay" :aria-label="day" @click="selectedDay=day">{{ Number(day.slice(-2)) }}</button>
      <button v-for="entry in week.segments.filter(item=>item.lane<3)" :key="entry.id" class="business-span" :class="{before:entry.continuesBefore,after:entry.continuesAfter}" :style="{gridColumn:`${entry.startCol+1} / span ${entry.endCol-entry.startCol+1}`,gridRow:entry.lane+2,background:businessColor(types,entry.kind)}" type="button" :title="`${entry.name} · ${entry.kind}`" @click.stop="$emit('open',entry.id)">{{ entry.name }}</button>
      <template v-for="(day,index) in week.days" :key="`more-${day}`"><el-popover v-if="overflow(week,day).length" placement="bottom" trigger="click" width="280"><template #reference><button class="overflow-button" type="button" :style="{gridColumn:index+1,gridRow:Math.min(3,week.lanes)+2}" @click="selectedDay=day">+{{ overflow(week,day).length }}项</button></template><p>{{ day }} 业务</p><el-button v-for="entry in businessOnDay(records,day)" :key="entry.id" text @click="$emit('open',entry.id)">{{ entry.name }}</el-button></el-popover></template>
    </div>
  </section>
</template>
<script setup>
import {computed,watch,ref} from 'vue'
import {businessColor} from '@/utils/crmBusinessTypes'
import {businessWeeks,businessOnDay} from '@/utils/businessCalendarLayout'
const props=defineProps({records:Array,types:Array});defineEmits(['open'])
const stamp=date=>`${date.getFullYear()}-${String(date.getMonth()+1).padStart(2,'0')}-${String(date.getDate()).padStart(2,'0')}`
const selectedDay=defineModel('selectedDay',{type:String,default:()=>new Date().toLocaleDateString('en-CA')}),month=ref(selectedDay.value.slice(0,7))
watch(selectedDay,day=>{month.value=day.slice(0,7)})
const title=computed(()=>`${Number(month.value.slice(0,4))}年${Number(month.value.slice(5))}月`),weeks=computed(()=>businessWeeks(props.records,month.value))
function shift(direction){const [y,m]=month.value.split('-').map(Number);selectedDay.value=stamp(new Date(y,m-1+direction,1))}function today(){selectedDay.value=stamp(new Date())}
function overflow(week,day){return week.segments.filter(entry=>entry.lane>=3&&businessOnDay([entry],day).length)}
</script>
<style scoped>
.business-calendar{border:1px solid var(--el-border-color);border-radius:16px;overflow:hidden;background:var(--el-bg-color);margin:16px 0}.calendar-navigation{display:flex;gap:12px;align-items:center;padding:12px}.calendar-navigation strong{flex:1}.weekdays,.calendar-week{display:grid;grid-template-columns:repeat(7,minmax(0,1fr))}.weekdays{text-align:center;padding:10px 0;color:var(--el-text-color-regular)}.calendar-week{border-top:1px solid var(--el-border-color-light);gap:3px 0;padding-bottom:5px;min-height:104px}.date-button{font:inherit;color:var(--el-text-color-primary);border:0;background:transparent;cursor:pointer;min-width:0}.date-button.selected{background:var(--el-color-primary-light-9);box-shadow:inset 0 0 0 2px var(--el-color-primary);border-radius:8px}.date-button.other{color:var(--el-text-color-secondary)}.business-span{font:inherit;font-size:12px;color:#2c2823;text-align:left;border:1px solid #a89c8c;border-radius:7px;padding:3px 8px;margin:0 3px;cursor:pointer;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;min-width:0}.business-span.before{border-top-left-radius:0;border-bottom-left-radius:0}.business-span.after{border-top-right-radius:0;border-bottom-right-radius:0}.overflow-button{border:0;background:transparent;font:inherit;font-size:12px;color:var(--el-text-color-primary);cursor:pointer;min-width:0}.business-span:focus-visible,.date-button:focus-visible{outline:2px solid var(--el-color-primary);outline-offset:-2px}@media(max-width:600px){.calendar-navigation{gap:6px;padding:8px}.business-span{padding:3px 4px;font-size:11px}.calendar-navigation strong{font-size:14px}}
</style>
