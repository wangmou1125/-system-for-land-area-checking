<!-- 根组件：通过 ConfigProvider 提供中文语言包，并承载路由出口。 -->
<template>
  <el-config-provider :locale="zhCn">
    <router-view />
  </el-config-provider>
</template>

<script setup>
import zhCn from 'element-plus/es/locale/lang/zh-cn'
</script>
