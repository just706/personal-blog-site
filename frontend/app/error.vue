<script setup lang="ts">
import type { NuxtError } from "#app";
defineProps<{ error: NuxtError }>();
</script>
<template>
  <NuxtLayout
    ><div class="wrap error-page">
      <p class="eyebrow">{{ error.statusCode }} / OFF THE MAP</p>
      <h1>
        {{
          error.statusCode === 404
            ? "这里还是一片未探索的空间。"
            : "页面暂时无法打开。"
        }}
      </h1>
      <p>
        {{
          error.statusCode === 404
            ? "地址可能有误，回到首页继续探索。"
            : "请稍后重试，或返回首页。"
        }}
      </p>
      <button class="button primary" @click="clearError({ redirect: '/' })">
        返回首页 <UiIcon />
      </button></div
  ></NuxtLayout>
</template>
