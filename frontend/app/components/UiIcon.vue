<script setup lang="ts">
withDefaults(defineProps<{ name?: string }>(), { name: "arrow" });
const paths: Record<string, string> = {
  arrow: "M4 12h15m-6-6 6 6-6 6",
  diagonal: "M6 18 18 6M6 6h12v12",
  search: "m16 16 5 5M18 10a8 8 0 1 1-16 0 8 8 0 0 1 16 0",
  back: "M20 12H5m6-6-6 6 6 6",
  pause: "M8 5v14M16 5v14",
  play: "m8 5 11 7-11 7Z",
  code: "m8 6-6 6 6 6m8-12 6 6-6 6m-3-15-2 18",
  menu: "M4 6h16M4 12h16M4 18h16",
  close: "m6 6 12 12M6 18 18 6",
};
</script>
<template>
  <svg
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    stroke-width="1.5"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
  >
    <path :d="paths[name] || paths.arrow" />
  </svg>
</template>
