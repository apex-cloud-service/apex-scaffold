<!--
  ${tableComment}管理页（由 apex-generator 生成）
  ------------------------------------------------------------------
  页面只保留 ProPage 装配，列表 / 搜索 / 表单 / 分页 / 校验全部在 schema.ts。
  修改展示或交互时改 schema.ts，不要在页面里堆模板样板。
-->
<template>
  <ProPage :schema="renderSchema" />
</template>

<script setup lang="ts">
import ProPage from '@/components/pro/ProPage.vue'
import { renderSchema } from './schema'
</script>
