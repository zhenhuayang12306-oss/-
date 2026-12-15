<template>
  <router-view />
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import { useElderCareStore } from './stores/elderCare'

const elderCare = useElderCareStore()
onMounted(() => {
  elderCare.applyTheme()
})
</script>
