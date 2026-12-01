export const businessColorNames=['浅黄','浅红','淡紫','浅蓝','浅绿','橙色','青绿','粉红']
export const businessColors=['#FFF9C4','#FFCDD2','#E1BEE7','#BBDEFB','#C8E6C9','#FFE0B2','#B2DFDB','#F8BBD0']
export function businessColor(catalog,name){return businessColors[catalog?.find(t=>t.name===name)?.color_index||0]}
