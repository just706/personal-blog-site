<script setup lang="ts">
const { data: projects, error: projectsError } = await useProjects();
const { data: articles, error: articlesError } = await useArticles();
const visibleProjects = computed(() =>
  Array.isArray(projects.value) ? projects.value : [],
);
useSeoMeta({ title: "just706 — 代码、思考与探索" });
</script>
<template>
  <div class="wrap studio-home">
    <section class="hero">
      <div class="hero-copy">
        <p class="eyebrow">
          <span class="tiny-cross">✳</span> WELCOME TO MY LITTLE STUDIO
        </p>
        <h1>
          以代码，<br />连接<span class="accent">想象</span>与现实<span
            class="title-dot"
            >.</span
          >
        </h1>
        <p class="hero-description">
          你好，我是 just706。<br />在这里记录技术探索，构建有趣的项目，<br
            class="desktop-break"
          />也留下一些关于创造的思考。
        </p>
        <div class="hero-actions">
          <NuxtLink class="button primary" to="/projects"
            >探索项目 <UiIcon /></NuxtLink
          ><NuxtLink class="text-link" to="/blog"
            >阅读文章 <UiIcon name="diagonal"
          /></NuxtLink>
        </div>
        <div class="hero-topics mono">
          <span>JAVA / FULL STACK</span><i /> <span>AI EXPLORER</span>
        </div>
      </div>
      <RoomScene />
    </section>
    <div class="hero-bottom mono">
      <span>IDEAS INTO REALITY.</span
      ><a href="#selected"
        >SCROLL TO EXPLORE <span aria-hidden="true">↓</span></a
      ><span class="desktop-only">THINK · BUILD · ITERATE</span>
    </div>
    <section id="selected" class="section-block">
      <div class="section-heading">
        <div>
          <p class="eyebrow">01 / SELECTED WORK</p>
          <h2>从想法，到作品<span class="accent">。</span></h2>
        </div>
        <NuxtLink class="text-link" to="/projects"
          >全部项目 <UiIcon
        /></NuxtLink>
      </div>
      <div class="project-grid">
        <ProjectCard
          v-for="project in visibleProjects"
          :key="project.slug"
          :project="project"
        />
      </div>
      <p v-if="projectsError" role="alert">项目暂时无法加载，请稍后再试。</p>
      <p v-else-if="!visibleProjects.length" class="quiet-note">
        项目正在整理中。
      </p>
    </section>
    <section class="section-block notes-section">
      <div class="section-heading">
        <div>
          <p class="eyebrow">02 / FIELD NOTES</p>
          <h2>思考，也值得记录<span class="accent">。</span></h2>
        </div>
        <NuxtLink class="text-link" to="/blog">全部文章 <UiIcon /></NuxtLink>
      </div>
      <div class="article-list">
        <ArticleRow
          v-for="(article, index) in articles"
          :key="article.slug"
          :article="article"
          :index="index"
        />
      </div>
      <p v-if="articlesError" role="alert">文章暂时无法加载，请稍后再试。</p>
    </section>
    <section class="closing-note">
      <p class="eyebrow">ALWAYS A WORK IN PROGRESS</p>
      <h2>保持好奇，持续构建。</h2>
      <NuxtLink class="text-link" to="/about"
        >更多关于我 <UiIcon name="diagonal" /></NuxtLink
      ><span class="closing-orbit" aria-hidden="true" />
    </section>
  </div>
</template>
