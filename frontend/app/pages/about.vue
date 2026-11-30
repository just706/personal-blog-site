<script setup lang="ts">
useSeoMeta({
  title: "关于 — just706",
  description: "关于 just706 和这个持续生长的技术空间。",
});
</script>
<template>
  <div class="wrap page about-page">
    <header class="page-heading">
      <p class="eyebrow">BEHIND THE SCREEN</p>
      <h1>
        你好，我是 <span class="accent">just706</span
        ><span class="title-dot">.</span>
      </h1>
      <p>一个喜欢探索，也在认真构建的人。</p>
    </header>
    <div class="about-grid">
      <div class="about-symbol" aria-hidden="true">
        <span>j<span class="accent">.</span></span>
        <div class="mono">CURIOUS BY NATURE<br />BUILDING BY CHOICE</div>
      </div>
      <div class="about-content">
        <h2>关于我</h2>
        <p>
          计算机科学与技术专业，预计 2028 年毕业。关注 Java 后端、全栈开发与 AI
          应用，希望把对技术的好奇变成可以使用的作品。
        </p>
        <p>
          开发中使用 AI
          辅助，也在逐模块理解已有代码，补足设计、验证与维护的能力。这里会记录完成的工作、真实的取舍，以及尚待解决的问题。
        </p>
        <h2>关于这个空间</h2>
        <p>
          它是一份持续更新的项目记录，也是一处整理思考的地方。首页保留一点科幻与想象，内容页专注于阅读。
        </p>
        <div class="about-links">
          <NuxtLink class="text-link" to="/projects"
            >看看我的项目 <UiIcon /></NuxtLink
          ><NuxtLink class="text-link" to="/blog"
            >阅读最近的记录 <UiIcon
          /></NuxtLink>
        </div>
        <p class="quiet-note">
          当前为本地预览。公开联系方式与简历入口将在资料确认后补充。
        </p>
      </div>
    </div>
  </div>
</template>
