<template>
  <el-tag v-if="value !== null && value !== undefined && value !== ''" :type="tagFor(options, value)" size="small">
    {{ labelOf(options, value) }}
  </el-tag>
  <span v-else>-</span>
</template>

<script setup lang="ts">
import { labelOf, tagFor, type Opt } from '@/utils/options'

defineProps<{ options: Opt[]; value: any }>()
</script>
