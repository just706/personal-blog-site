<script setup lang="ts">
const route = useRoute();
const { data: project, error } = await useFetch<
  import("~/data/content").Project
>(() => `/api/projects/${encodeURIComponent(String(route.params.slug))}`);
if (error.value)
  throw createError({
    statusCode: error.value.statusCode === 404 ? 404 : 503,
    statusMessage:
      error.value.statusCode === 404
        ? "Project not found"
        : "Projects unavailable",
    message:
      error.value.statusCode === 404
        ? "这个项目还没有被收录。"
        : "项目暂时无法加载，请稍后再试。",
  });
useSeoMeta({
  title: () => `${project.value?.name} — just706`,
  description: () => project.value?.description,
});
</script>
<template>
  <div v-if="project" class="wrap page detail-page">
    <NuxtLink class="back-link" to="/projects"
      ><UiIcon name="back" />全部项目</NuxtLink
    >
    <header class="page-heading">
      <p class="eyebrow">
        PROJECT / {{ project.number }} · {{ project.status }}
      </p>
      <h1>{{ project.name }}<span class="accent">.</span></h1>
      <p>{{ project.subtitle }}</p>
      <div class="tags">
        <span v-for="tag in project.tags" :key="tag">{{ tag }}</span>
      </div>
    </header>
    <div class="project-banner" :class="`project-${project.slug}`">
      <ProjectArt :kind="project.slug" /><span class="mono"
        >{{ project.name.toUpperCase() }} / PROJECT NOTES</span
      >
    </div>
    <MarkdownReader :source="project.body" toc />
  </div>
</template>
