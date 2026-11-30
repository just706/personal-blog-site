<script setup lang="ts">
const route = useRoute();
const { data: article, error } = await useFetch<
  import("~/data/content").Article
>(() => `/api/articles/${encodeURIComponent(String(route.params.slug))}`);
if (error.value)
  throw createError({
    statusCode: error.value.statusCode === 404 ? 404 : 503,
    statusMessage:
      error.value.statusCode === 404
        ? "Article not found"
        : "Articles unavailable",
    message:
      error.value.statusCode === 404
        ? "这篇文章还没有被收录。"
        : "文章暂时无法加载，请稍后再试。",
  });
useSeoMeta({
  title: () => `${article.value?.title} — just706`,
  description: () => article.value?.excerpt,
  ogType: "article",
});
</script>
<template>
  <div v-if="article" class="wrap page detail-page">
    <NuxtLink class="back-link" to="/blog"
      ><UiIcon name="back" />全部文章</NuxtLink
    >
    <header class="page-heading article-heading">
      <p class="eyebrow">{{ article.category }} / FIELD NOTES</p>
      <h1>{{ article.title }}</h1>
      <div class="article-byline">
        <span class="author-avatar">j.</span><span>just706</span
        ><time :datetime="article.date">{{ article.date.slice(0, 10) }}</time>
      </div>
      <p>{{ article.excerpt }}</p>
    </header>
    <MarkdownReader :source="article.body" toc />
    <div class="article-end">
      <span class="mono">END OF NOTE</span
      ><NuxtLink class="text-link" to="/blog">继续阅读 <UiIcon /></NuxtLink>
    </div>
  </div>
</template>
