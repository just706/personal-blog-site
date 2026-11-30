<script setup lang="ts">
const props = defineProps<{ authorization: string }>();
const emit = defineEmits<{ insert: [url: string] }>();
const uploading = ref(false);
const feedback = ref("");
async function upload(event: Event) {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  if (!file) return;
  if (file.size > 5 * 1024 * 1024) {
    feedback.value = "图片不能超过 5 MB。";
    input.value = "";
    return;
  }
  uploading.value = true;
  feedback.value = "";
  try {
    const csrf = await $fetch<{ token: string }>("/api/csrf");
    const headers: Record<string, string> = { "X-XSRF-TOKEN": csrf.token };
    if (props.authorization) headers.Authorization = props.authorization;
    const form = new FormData();
    form.append("file", file);
    const result = await $fetch<{ url: string }>("/api/admin/media", {
      method: "POST",
      headers,
      body: form,
    });
    emit("insert", result.url);
    feedback.value = "图片已上传并插入正文，发布前仅作者可见。";
  } catch {
    feedback.value =
      "上传失败。请选择不超过 5 MB 的 PNG、JPEG 或 GIF 图片并重试。";
  } finally {
    uploading.value = false;
    input.value = "";
  }
}
</script>
<template>
  <div class="media-upload">
    <label
      >添加图片（PNG、JPEG 或 GIF，最大 5 MB）<input
        type="file"
        accept="image/png,image/jpeg,image/gif"
        :disabled="uploading"
        @change="upload" /></label
    ><span role="status">{{ uploading ? "正在上传…" : feedback }}</span>
  </div>
</template>
