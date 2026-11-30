<script setup lang="ts">
import { renderMarkdown } from "~/utils/markdown";
const props = defineProps<{
  source: string;
  toc?: boolean;
  previewImages?: Record<string, string>;
}>();
const rendered = computed(() =>
  renderMarkdown(props.source, props.previewImages),
);
const article = ref<HTMLElement>();
const fontSize = ref(16);
const progress = ref(0);
const copyMessage = ref("");
function updateProgress() {
  if (!article.value) return;
  const bounds = article.value.getBoundingClientRect();
  const distance = Math.max(1, bounds.height - window.innerHeight * 0.5);
  progress.value = Math.min(
    100,
    Math.max(0, ((window.innerHeight * 0.5 - bounds.top) / distance) * 100),
  );
}
async function copyCode(event: MouseEvent) {
  const target = event.target as HTMLElement;
  if (!target.matches(".copy-code")) return;
  const code = target.parentElement?.querySelector("code")?.textContent;
  if (code === undefined) return;
  try {
    await navigator.clipboard.writeText(code);
    copyMessage.value = "代码已复制";
  } catch {
    copyMessage.value = "复制失败，请手动选择代码";
  }
}
function prepareCode() {
  if (!props.toc || !article.value) return;
  for (const pre of article.value.querySelectorAll("pre")) {
    if (pre.querySelector(".copy-code")) continue;
    const button = document.createElement("button");
    button.type = "button";
    button.className = "copy-code";
    button.textContent = "复制代码";
    pre.prepend(button);
  }
  updateProgress();
}
watch(rendered, () => nextTick(prepareCode));
watch(fontSize, () => nextTick(updateProgress));
onMounted(() => {
  if (!props.toc) return;
  prepareCode();
  window.addEventListener("scroll", updateProgress, { passive: true });
  window.addEventListener("resize", updateProgress);
});
onBeforeUnmount(() => {
  window.removeEventListener("scroll", updateProgress);
  window.removeEventListener("resize", updateProgress);
});
</script>
<template>
  <div v-if="toc" class="reading-progress" aria-hidden="true">
    <span :style="{ width: `${progress}%` }" />
  </div>
  <div v-if="toc" class="reader-tools" aria-label="阅读设置">
    <span>正文字号</span>
    <button
      type="button"
      aria-label="缩小正文字号"
      :disabled="fontSize <= 14"
      @click="fontSize -= 1"
    >
      A−
    </button>
    <span class="mono">{{ fontSize }}</span>
    <button
      type="button"
      aria-label="放大正文字号"
      :disabled="fontSize >= 20"
      @click="fontSize += 1"
    >
      A+
    </button>
    <span class="copy-status" role="status">{{ copyMessage }}</span>
  </div>
  <div :class="{ 'reader-layout': toc }">
    <article
      ref="article"
      class="prose"
      :style="toc ? { '--reader-font-size': `${fontSize}px` } : undefined"
      @click="copyCode"
      v-html="rendered.html"
    />
    <aside v-if="toc && rendered.headings.length" class="toc">
      <details open>
        <summary>本篇目录 <span class="mono">CONTENTS</span></summary>
        <nav aria-label="文章目录">
          <a
            v-for="heading in rendered.headings"
            :key="heading.id"
            :href="`#${heading.id}`"
            >{{ heading.text }}</a
          >
        </nav>
      </details>
    </aside>
  </div>
</template>
