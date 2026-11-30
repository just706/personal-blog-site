<script setup lang="ts">
import type { Article } from "~/data/content";
defineProps<{ article: Article; index: number }>();
</script>
<template>
  <NuxtLink class="article-row" :to="`/blog/${article.slug}`"
    ><span class="article-number mono">{{
      String(index + 1).padStart(2, "0")
    }}</span>
    <div class="article-info">
      <div class="article-meta">
        <span class="accent">{{ article.category }}</span>
      </div>
      <h3>{{ article.title }}</h3>
      <p>{{ article.excerpt }}</p>
    </div>
    <span class="article-date mono">{{
      article.date.slice(5, 10).replace("-", ".")
    }}</span><UiIcon name="diagonal"
  /></NuxtLink>
</template>
