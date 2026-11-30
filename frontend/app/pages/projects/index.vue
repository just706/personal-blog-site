<script setup lang="ts">
const { data: projects, error: projectsError } = await useProjects();
useSeoMeta({
  title: "项目 — just706",
  description: "从 AI 应用到交互原型，记录作品的背景与取舍。",
});
</script>
<template>
  <div class="wrap page">
    <header class="page-heading">
      <p class="eyebrow">SELECTED WORK / PROJECTS</p>
      <h1>把想法，变成作品<span class="accent">。</span></h1>
      <p>
        一些持续迭代的项目，一些小规模的实验。<br />每一件作品，都是一次从问题出发的探索。
      </p>
    </header>
    <div class="project-grid">
      <ProjectCard
        v-for="project in projects"
        :key="project.slug"
        :project="project"
      />
    </div>
    <p v-if="projectsError" role="alert">项目暂时无法加载，请稍后再试。</p>
    <p v-else-if="!projects.length" class="quiet-note">项目正在整理中。</p>
  </div>
</template>
