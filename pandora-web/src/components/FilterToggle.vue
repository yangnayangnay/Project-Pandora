<template><el-button class="product-filter-toggle" :aria-expanded="expanded" :aria-controls="controls" @click="$emit('update:expanded',!expanded)">筛选{{ count?` (${count})`:'' }}<el-icon><ArrowUp v-if="expanded"/><ArrowDown v-else/></el-icon></el-button></template>
<script setup>
import {ArrowUp,ArrowDown} from '@element-plus/icons-vue'
defineProps({expanded:Boolean,count:{type:Number,default:0},controls:String});defineEmits(['update:expanded'])
</script>
<style scoped>.product-filter-toggle .el-icon{margin-left:6px}.product-filter-toggle{min-width:88px}</style>
