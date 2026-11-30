<script setup lang="ts">
defineProps<{ kind: string }>();
</script>
<template>
  <svg class="project-art" viewBox="0 0 440 230" fill="none" aria-hidden="true">
    <g stroke="currentColor" opacity=".15">
      <path
        d="M0 57h440M0 115h440M0 173h440M55 0v230M110 0v230M165 0v230M220 0v230M275 0v230M330 0v230M385 0v230"
      />
    </g>
    <g v-if="kind === 'ai-tutor'" stroke="currentColor">
      <path
        opacity=".3"
        d="m65 60 95 57 60-69 65 69 90-57M65 175l95-58 60 66 65-66 90 58M65 60v115m310-115v115M220 48v135M160 117h125"
      />
      <path
        d="m220 65 45 26v52l-45 26-45-26V91Z"
        fill="currentColor"
        fill-opacity=".05"
      />
      <path d="m220 82 30 17v34l-30 17-30-17V99Z" stroke-width="2" />
      <path d="m220 82 30 51h-60Z" opacity=".5" />
      <circle
        v-for="(point, index) in [
          [65, 60],
          [65, 175],
          [375, 60],
          [375, 175],
          [160, 117],
          [285, 117],
        ]"
        :key="index"
        :cx="point[0]"
        :cy="point[1]"
        r="5"
        fill="#0f1921"
      />
      <path d="M32 24h32M32 24v24M408 206h-32M408 206v-24" opacity=".5" />
    </g>
    <g v-else-if="kind === 'zero-gravity'" stroke="currentColor">
      <ellipse
        cx="220"
        cy="118"
        rx="110"
        ry="34"
        transform="rotate(-25 220 118)"
        opacity=".5"
      />
      <ellipse
        cx="220"
        cy="118"
        rx="110"
        ry="34"
        transform="rotate(35 220 118)"
        opacity=".25"
      />
      <circle cx="220" cy="118" r="46" fill="currentColor" fill-opacity=".04" />
      <path
        d="m220 80 33 19v38l-33 19-33-19V99Zm0 0v76m-33-57 33 19 33-19m-33 19v38"
        opacity=".75"
      />
      <circle cx="318" cy="78" r="5" fill="currentColor" />
      <path d="M104 178h28m-14-14v28" opacity=".4" />
    </g>
    <g v-else stroke="currentColor">
      <path
        v-for="y in [50, 85, 120, 155, 190]"
        :key="y"
        :d="`M100 ${y} 220 50 340 ${240 - y}M100 ${y} 220 120 340 ${y}M100 ${y} 220 190 340 ${y}`"
        opacity=".15"
      />
      <g v-for="x in [100, 220, 340]" :key="x">
        <circle
          v-for="y in [50, 85, 120, 155, 190]"
          :key="y"
          :cx="x"
          :cy="y"
          :r="x === 220 ? 6 : 4"
          fill="#101820"
        />
      </g>
      <circle cx="220" cy="120" r="15" opacity=".5" />
      <circle cx="220" cy="120" r="6" fill="currentColor" />
    </g>
  </svg>
</template>
