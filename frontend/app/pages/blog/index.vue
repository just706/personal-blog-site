<script setup lang="ts">
const route = useRoute();
const search = ref(typeof route.query.q === "string" ? route.query.q : "");
const tag = ref("全部");
const page = ref(1);
const { data: tagData, error: tagError } = await useFetch<string[]>(
  "/api/articles/tags",
  { default: () => [] },
);
const tags = computed(() => ["全部", ...(tagData.value ?? [])]);
const query = computed(() => ({
  q: search.value.trim(),
  tag: tag.value === "全部" ? "" : tag.value,
  page: page.value - 1,
  size: 10,
}));
const {
  data,
  error: articlesError,
  status,
} = await useFetch<{
  items: import("~/data/content").Article[];
  total: number;
}>("/api/articles", { query });
const displayed = computed(() => data.value?.items ?? []);
const totalPages = computed(() =>
  Math.max(1, Math.ceil((data.value?.total ?? 0) / 10)),
);
watch([search, tag], () => {
  page.value = 1;
});
function reset() {
  search.value = "";
  tag.value = "全部";
}
useSeoMeta({
  title: "文章 — just706",
  description: "记录工程实践、技术思考与设计探索。",
});
</script>
<template>
  <div class="wrap page">
    <header class="page-heading">
      <p class="eyebrow">FIELD NOTES / IDEAS & EXPLORATIONS</p>
      <h1>写下来，想清楚<span class="accent">。</span></h1>
      <p>关于代码、设计，以及把事情做好的过程。</p>
    </header>
    <div class="blog-tools">
      <label class="search-field"
        ><UiIcon name="search" /><span class="sr-only">搜索文章</span
        ><input
          id="search"
          v-model="search"
          type="search"
          placeholder="搜索标题、摘要或标签…"
          autocomplete="off" /></label
      ><span class="mono result-count" aria-live="polite"
        >{{ data?.total ?? 0 }} 篇文章</span
      >
    </div>
    <div class="filter-tags" aria-label="按标签筛选">
      <button
        v-for="item in tags"
        :key="item"
        :aria-pressed="tag === item"
        @click="tag = item"
      >
        {{ item }}
      </button>
    </div>
    <p v-if="articlesError || tagError" role="alert">
      文章暂时无法加载，请稍后再试。
    </p>
    <p v-else-if="status === 'pending'" role="status">正在加载文章…</p>
    <div v-else-if="displayed.length" class="article-list">
      <ArticleRow
        v-for="(article, index) in displayed"
        :key="article.slug"
        :article="article"
        :index="(page - 1) * 10 + index"
      />
    </div>
    <div v-else class="empty-state">
      <UiIcon name="search" />
      <h2>还没有找到这篇文章</h2>
      <p>换一个关键词，或试试其他标签。</p>
      <button class="button" @click="reset">清除筛选</button>
    </div>
    <nav v-if="totalPages > 1" class="pagination" aria-label="文章分页">
      <button :disabled="page === 1" @click="page--">上一页</button
      ><span>{{ page }} / {{ totalPages }}</span
      ><button :disabled="page === totalPages" @click="page++">下一页</button>
    </nav>
  </div>
</template>
