<script setup lang="ts">
import ChatDialog from './components/ChatDialog.vue';
</script>

<template>
  <ChatDialog />
</template>

<style>
*,
*::before,
*::after {
  box-sizing: border-box;
}

html,
body,
#app {
  margin: 0;
  min-height: 100%;
  font-family: system-ui, -apple-system, 'Segoe UI', Roboto, 'PingFang SC',
    'Microsoft YaHei', sans-serif;
  background: linear-gradient(160deg, #eef2ff 0%, #faf5ff 45%, #fff7ed 100%);
}
</style>
