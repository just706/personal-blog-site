<script setup lang="ts">
const props = defineProps<{ source: string; authorization: string }>();
const imageUrls = ref<Record<string, string>>({});
let active = true;
let generation = 0;
function clear(urls: Record<string, string>) {
  for (const url of Object.values(urls)) URL.revokeObjectURL(url);
}
async function update() {
  const turn = ++generation;
  const matches = [
    ...new Set(
      props.source.match(
        /\/api\/media\/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/g,
      ) ?? [],
    ),
  ];
  const next: Record<string, string> = {};
  await Promise.all(
    matches.map(async (url) => {
      try {
        const headers: Record<string, string> = {};
        if (props.authorization) headers.Authorization = props.authorization;
        const image = await $fetch<Blob>(
          url.replace("/api/media/", "/api/admin/media/"),
          { headers, responseType: "blob" },
        );
        next[url] = URL.createObjectURL(image);
      } catch {
        /* 未能读取的图片继续使用公开地址。 */
      }
    }),
  );
  if (!active || turn !== generation) {
    clear(next);
    return;
  }
  clear(imageUrls.value);
  imageUrls.value = next;
}
onMounted(() => {
  watch(() => [props.source, props.authorization], update, { immediate: true });
});
onBeforeUnmount(() => {
  active = false;
  generation++;
  clear(imageUrls.value);
});
</script>
<template>
  <MarkdownReader :source="source" :preview-images="imageUrls" />
</template>
