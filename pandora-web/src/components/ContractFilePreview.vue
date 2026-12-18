<template>
  <el-dialog :model-value="modelValue" :title="title" width="min(960px, 96vw)"
    destroy-on-close @update:model-value="$emit('update:modelValue', $event)">
    <iframe v-if="url && file.type === 'application/pdf'" :src="url" :title="title" class="pdf-preview" />
    <img v-else-if="url" :src="url" :alt="title" class="image-preview" />
  </el-dialog>
</template>

<script setup>
import { ref, watch } from 'vue'

const props = defineProps({ modelValue: Boolean, file: Blob, title: String })
defineEmits(['update:modelValue'])
const url = ref('')

watch(() => props.modelValue ? props.file : null, (file, _, cleanup) => {
  url.value = file ? URL.createObjectURL(file) : ''
  if (url.value) {
    const objectUrl = url.value
    cleanup(() => URL.revokeObjectURL(objectUrl))
  }
}, { immediate: true })
</script>

<style scoped>
.pdf-preview { width: 100%; height: 68vh; border: 0; }
.image-preview { display: block; max-width: 100%; max-height: 72vh; margin: auto; object-fit: contain; }
</style>
