<script setup lang="ts">
const route = useRoute();
const menuOpen = ref(false);
watch(
  () => route.fullPath,
  () => {
    menuOpen.value = false;
  },
);
const links = [
  { to: "/projects", text: "项目" },
  { to: "/blog", text: "文章" },
  { to: "/about", text: "关于" },
];
</script>
<template>
  <a class="skip-link" href="#main">跳转到正文</a>
  <div class="site-shell public-warm">
    <header class="site-header wrap">
      <NuxtLink class="brand" to="/" aria-label="just706 首页"
        ><span class="brand-symbol">j.</span
        ><span>just706<span class="brand-suffix"> / blog</span></span></NuxtLink
      >
      <nav class="desktop-nav" aria-label="主导航">
        <NuxtLink v-for="link in links" :key="link.to" :to="link.to">{{
          link.text
        }}</NuxtLink>
      </nav>
      <div class="header-tools">
        <span class="preview-pill"><i /> 本地预览</span
        ><NuxtLink class="icon-button" to="/blog#search" aria-label="搜索文章"
          ><UiIcon name="search" /></NuxtLink
        ><button
          class="icon-button mobile-menu"
          :aria-expanded="menuOpen"
          aria-controls="mobile-nav"
          aria-label="切换导航"
          @click="menuOpen = !menuOpen"
        >
          <UiIcon :name="menuOpen ? 'close' : 'menu'" />
        </button>
      </div>
    </header>
    <nav
      v-if="menuOpen"
      id="mobile-nav"
      class="mobile-nav wrap"
      aria-label="手机导航"
    >
      <NuxtLink v-for="link in links" :key="link.to" :to="link.to"
        >{{ link.text }}<UiIcon
      /></NuxtLink>
    </nav>
    <main id="main" tabindex="-1"><slot /></main>
    <footer class="site-footer wrap">
      <div>
        <NuxtLink class="brand footer-brand" to="/"
          >just706<span class="accent">.</span></NuxtLink
        >
        <p>把探索写进代码，把思考留在这里。</p>
      </div>
      <div class="footer-right">
        <div>
          <NuxtLink to="/about">关于这个空间</NuxtLink
          ><NuxtLink to="/admin"
            >内容工作台 <span aria-hidden="true">↗</span></NuxtLink
          >
        </div>
        <p>
          © 2026 just706 · 本地预览 ·
          <a href="https://vibefather.ai/t/isometric-3d-room-portfolio"
            >Design inspired by VibeFather</a
          >
        </p>
      </div>
    </footer>
  </div>
</template>
