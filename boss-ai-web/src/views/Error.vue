<template>
  <div class="page-card">
    <el-card>
      <el-result :icon="code === '403' ? 'warning' : 'error'" :title="code === '403' ? '403 无访问权限' : '404 页面不存在'">
        <template #sub-title>
          <p>{{ code === '403' ? '当前账号没有访问该页面的权限，请切换账号或返回首页。' : '你访问的页面不存在或已被移除。' }}</p>
        </template>
        <template #extra>
          <el-button type="primary" @click="$router.replace('/home')">返回首页</el-button>
          <el-button @click="$router.back()">返回上一页</el-button>
        </template>
      </el-result>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const code = computed(() => String(route.params.code || route.meta.code || '404'))
</script>
