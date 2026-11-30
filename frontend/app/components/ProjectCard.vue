<script setup lang="ts">
import type { Project } from "~/data/content";
defineProps<{ project: Project }>();
function spotlight(event: PointerEvent) {
  if (
    event.pointerType !== "mouse" ||
    window.matchMedia("(prefers-reduced-motion: reduce)").matches
  )
    return;
  const el = event.currentTarget as HTMLElement;
  const rect = el.getBoundingClientRect();
  el.style.setProperty("--spot-x", `${event.clientX - rect.left}px`);
  el.style.setProperty("--spot-y", `${event.clientY - rect.top}px`);
}
</script>
<template>
  <NuxtLink
    :to="`/projects/${project.slug}`"
    class="project-card"
    :class="`project-${project.slug}`"
    @pointermove="spotlight"
  >
    <div class="project-image">
      <span class="project-number mono">PROJECT / {{ project.number }}</span
      ><ProjectArt :kind="project.slug" /><span class="project-status"
        ><i />{{ project.status }}</span
      >
    </div>
    <div class="project-card-body">
      <div class="project-title">
        <h3>{{ project.name }}</h3>
        <UiIcon name="diagonal" />
      </div>
      <p>{{ project.description }}</p>
      <div class="tags">
        <span v-for="tag in project.tags" :key="tag">{{ tag }}</span>
      </div>
    </div>
  </NuxtLink>
</template>
