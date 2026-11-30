<script setup lang="ts">
const host = ref<HTMLElement>();
const status = ref<"loading" | "ready" | "static">("loading");
const paused = ref(false);
const reducedMotion = ref(false);
const animated = ref(false);
let dispose: (() => void) | undefined;
let sync: (() => void) | undefined;
let alive = true;

onMounted(async () => {
  const element = host.value!;
  const preference = window.matchMedia("(prefers-reduced-motion: reduce)");
  reducedMotion.value = preference.matches;
  let renderer: import("three").WebGLRenderer | undefined;
  let scene: import("three").Scene | undefined;
  let frame = 0;
  let observer: IntersectionObserver | undefined;
  let resize: ResizeObserver | undefined;
  let visible = true;
  let failed = false;
  let angle = 0;
  let previousTime = 0;
  let pointerX = 0;
  let pointerY = 0;
  let tiltX = 0;
  let tiltY = 0;
  function onPointerMove(event: PointerEvent) {
    if (event.pointerType === "touch") return;
    const bounds = element.getBoundingClientRect();
    pointerX = ((event.clientX - bounds.left) / bounds.width - 0.5) * 0.24;
    pointerY = ((event.clientY - bounds.top) / bounds.height - 0.5) * 0.16;
  }
  function onPointerLeave() {
    pointerX = 0;
    pointerY = 0;
  }
  const stop = () => {
    cancelAnimationFrame(frame);
    frame = 0;
    animated.value = false;
    previousTime = 0;
  };
  const clean = () => {
    stop();
    observer?.disconnect();
    resize?.disconnect();
    preference.removeEventListener("change", onPreference);
    document.removeEventListener("visibilitychange", onVisibility);
    element.removeEventListener("pointermove", onPointerMove);
    element.removeEventListener("pointerleave", onPointerLeave);
    if (renderer) {
      renderer.domElement.removeEventListener("webglcontextlost", onLost);
      scene?.traverse((object) => {
        const mesh = object as import("three").Mesh;
        mesh.geometry?.dispose();
        const materials = Array.isArray(mesh.material)
          ? mesh.material
          : [mesh.material];
        materials.forEach((material) => material?.dispose());
      });
      renderer.dispose();
      renderer.forceContextLoss();
      renderer.domElement.remove();
      renderer = undefined;
    }
  };
  function onPreference() {
    reducedMotion.value = preference.matches;
    sync?.();
  }
  function onVisibility() {
    sync?.();
  }
  function onLost(event: Event) {
    event.preventDefault();
    failed = true;
    status.value = "static";
    stop();
  }
  dispose = clean;
  preference.addEventListener("change", onPreference);
  document.addEventListener("visibilitychange", onVisibility);
  element.addEventListener("pointermove", onPointerMove);
  element.addEventListener("pointerleave", onPointerLeave);
  try {
    const THREE = await import("three");
    if (!alive) return;
    scene = new THREE.Scene();
    const camera = new THREE.PerspectiveCamera(34, 1, 0.1, 100);
    camera.position.set(0, 0.3, 8.8);
    renderer = new THREE.WebGLRenderer({
      alpha: true,
      antialias: true,
      powerPreference: "low-power",
    });
    renderer.setClearColor(0x000000, 0);
    renderer.setPixelRatio(
      Math.min(window.devicePixelRatio, window.innerWidth < 700 ? 1.25 : 1.75),
    );
    renderer.outputColorSpace = THREE.SRGBColorSpace;
    renderer.domElement.setAttribute("aria-hidden", "true");
    renderer.domElement.addEventListener("webglcontextlost", onLost);
    element.appendChild(renderer.domElement);
    const core = new THREE.Group();
    scene.add(core);
    core.rotation.z = 0.22;

    const inner = new THREE.IcosahedronGeometry(0.95, 0);
    core.add(
      new THREE.Mesh(
        inner,
        new THREE.MeshPhysicalMaterial({
          color: 0x243b46,
          metalness: 0.75,
          roughness: 0.24,
          transparent: true,
          opacity: 0.74,
          flatShading: true,
          side: THREE.DoubleSide,
        }),
      ),
    );
    core.add(
      new THREE.LineSegments(
        new THREE.EdgesGeometry(inner),
        new THREE.LineBasicMaterial({
          color: 0xb1fff2,
          transparent: true,
          opacity: 0.9,
        }),
      ),
    );
    const cage = new THREE.IcosahedronGeometry(1.28, 0);
    core.add(
      new THREE.LineSegments(
        new THREE.EdgesGeometry(cage),
        new THREE.LineBasicMaterial({
          color: 0x6fb7ad,
          transparent: true,
          opacity: 0.27,
        }),
      ),
    );
    cage.dispose();
    const nucleus = new THREE.Mesh(
      new THREE.OctahedronGeometry(0.38),
      new THREE.MeshBasicMaterial({
        color: 0xc5fff0,
        transparent: true,
        opacity: 0.75,
        wireframe: true,
      }),
    );
    core.add(nucleus);
    core.add(
      new THREE.Mesh(
        new THREE.IcosahedronGeometry(1.12, 1),
        new THREE.MeshPhysicalMaterial({
          color: 0x64d8ca,
          metalness: 0.35,
          roughness: 0.18,
          transparent: true,
          opacity: 0.075,
          side: THREE.DoubleSide,
          depthWrite: false,
        }),
      ),
    );
    const rings = new THREE.Group();
    rings.rotation.set(1.08, 0.3, -0.32);
    scene.add(rings);
    const ringMaterial = new THREE.MeshBasicMaterial({
      color: 0x7ed6c7,
      transparent: true,
      opacity: 0.62,
    });
    for (const radius of [1.88, 2.05, 2.48]) {
      const ring = new THREE.Mesh(
        new THREE.TorusGeometry(
          radius,
          radius === 2.05 ? 0.009 : 0.004,
          6,
          180,
        ),
        ringMaterial.clone(),
      );
      if (radius === 2.48) ring.material.opacity = 0.2;
      rings.add(ring);
    }
    ringMaterial.dispose();
    for (const [radius, start, length] of [
      [1.97, 0.2, 0.85],
      [2.31, 2.4, 0.65],
      [2.38, 4.4, 0.38],
    ] as const) {
      const arc = new THREE.Mesh(
        new THREE.TorusGeometry(radius, 0.012, 6, 64, length),
        new THREE.MeshBasicMaterial({
          color: 0xa4fff0,
          transparent: true,
          opacity: 0.7,
        }),
      );
      arc.rotation.z = start;
      rings.add(arc);
    }
    const orbit2 = new THREE.Mesh(
      new THREE.TorusGeometry(1.8, 0.005, 6, 150),
      new THREE.MeshBasicMaterial({
        color: 0x7ca9b5,
        transparent: true,
        opacity: 0.36,
      }),
    );
    orbit2.rotation.set(0.6, 1.2, 0.4);
    scene.add(orbit2);
    const ticks = new THREE.BufferGeometry();
    const positions: number[] = [];
    for (let i = 0; i < 90; i++) {
      const a = (i / 90) * Math.PI * 2;
      const r = i % 5 === 0 ? 2.26 : 2.2;
      positions.push(
        Math.cos(a) * 2.14,
        Math.sin(a) * 2.14,
        0,
        Math.cos(a) * r,
        Math.sin(a) * r,
        0,
      );
    }
    ticks.setAttribute(
      "position",
      new THREE.Float32BufferAttribute(positions, 3),
    );
    rings.add(
      new THREE.LineSegments(
        ticks,
        new THREE.LineBasicMaterial({
          color: 0x8cc9c1,
          transparent: true,
          opacity: 0.5,
        }),
      ),
    );
    const marker = new THREE.Mesh(
      new THREE.SphereGeometry(0.045, 12, 8),
      new THREE.MeshBasicMaterial({ color: 0xe6d3a0 }),
    );
    marker.position.set(2.05, 0, 0);
    rings.add(marker);
    const stars = new THREE.BufferGeometry();
    const starPositions: number[] = [];
    let seed = 706;
    const random = () => {
      seed = (seed * 16807) % 2147483647;
      return (seed - 1) / 2147483646;
    };
    for (let i = 0; i < (window.innerWidth < 700 ? 85 : 160); i++)
      starPositions.push(
        (random() - 0.5) * 9,
        (random() - 0.5) * 7,
        -1 - random() * 3,
      );
    stars.setAttribute(
      "position",
      new THREE.Float32BufferAttribute(starPositions, 3),
    );
    scene.add(
      new THREE.Points(
        stars,
        new THREE.PointsMaterial({
          color: 0x86b4bb,
          size: 0.016,
          transparent: true,
          opacity: 0.56,
        }),
      ),
    );
    const dust = new THREE.BufferGeometry();
    const dustPositions: number[] = [];
    for (let i = 0; i < 65; i++) {
      const a = random() * Math.PI * 2;
      const radius = 1.35 + random() * 1.25;
      dustPositions.push(
        Math.cos(a) * radius,
        (random() - 0.5) * 1.5,
        Math.sin(a) * radius,
      );
    }
    dust.setAttribute(
      "position",
      new THREE.Float32BufferAttribute(dustPositions, 3),
    );
    core.add(
      new THREE.Points(
        dust,
        new THREE.PointsMaterial({
          color: 0xa4fff0,
          size: 0.025,
          transparent: true,
          opacity: 0.65,
          depthWrite: false,
        }),
      ),
    );
    scene.add(new THREE.AmbientLight(0x74afbc, 2.8));
    const key = new THREE.PointLight(0xb8fff0, 40);
    key.position.set(2, 3, 3);
    scene.add(key);
    const fill = new THREE.PointLight(0x3f659f, 20);
    fill.position.set(-3, -2, 2);
    scene.add(fill);
    function render() {
      if (renderer && scene && !failed) renderer.render(scene, camera);
    }
    function tick(time: number) {
      if (!alive || !renderer || failed) return;
      const delta = previousTime
        ? Math.min((time - previousTime) / 1000, 0.05)
        : 0;
      previousTime = time;
      angle += delta * 0.12;
      const easing = 1 - Math.exp(-delta * 4);
      tiltX += (pointerX - tiltX) * easing;
      tiltY += (pointerY - tiltY) * easing;
      core.rotation.y = angle + tiltX;
      core.rotation.x = 0.18 + Math.sin(angle * 0.7) * 0.1 + tiltY;
      rings.rotation.z = -0.32 + Math.sin(angle * 0.35) * 0.05;
      nucleus.rotation.y = -angle * 1.8;
      marker.position.set(
        Math.cos(angle * 1.3) * 2.05,
        Math.sin(angle * 1.3) * 2.05,
        0,
      );
      render();
      frame = requestAnimationFrame(tick);
    }
    sync = () => {
      stop();
      if (
        !failed &&
        visible &&
        !document.hidden &&
        !paused.value &&
        !reducedMotion.value
      ) {
        animated.value = true;
        frame = requestAnimationFrame(tick);
      } else if (visible && !document.hidden) render();
    };
    resize = new ResizeObserver(() => {
      if (!renderer) return;
      const { width, height } = element.getBoundingClientRect();
      if (!width || !height) return;
      camera.aspect = width / height;
      camera.updateProjectionMatrix();
      renderer.setSize(width, height);
      render();
    });
    resize.observe(element);
    observer = new IntersectionObserver(
      (entries) => {
        visible = entries[0]?.isIntersecting ?? false;
        sync?.();
      },
      { threshold: 0.05 },
    );
    observer.observe(element);
    status.value = "ready";
    sync();
  } catch {
    clean();
    status.value = "static";
  }
});
watch(paused, () => sync?.());
onBeforeUnmount(() => {
  alive = false;
  sync = undefined;
  dispose?.();
});
</script>
<template>
  <div
    class="hero-scene"
    role="group"
    aria-label="原创全息轨道主视觉"
    :data-scene-state="status"
    :data-animating="animated"
  >
    <div class="scene-glow" />
    <span class="scene-caption mono">FIG. 01 — THE ORIGIN</span>
    <svg
      v-show="status !== 'ready'"
      class="scene-fallback"
      viewBox="0 0 600 540"
      fill="none"
      aria-hidden="true"
    >
      <g transform="translate(300 270)" stroke="#8ed8cb">
        <ellipse rx="222" ry="81" transform="rotate(-25)" opacity=".5" />
        <ellipse rx="232" ry="87" transform="rotate(-25)" opacity=".2" />
        <ellipse rx="163" ry="67" transform="rotate(65)" opacity=".3" />
        <path
          d="m0-100 87 50v100L0 100-87 50V-50ZM0-100v200m-87-150L0 0l87-50M-87 50 0 0l87 50"
          fill="#83e4d0"
          fill-opacity=".06"
        />
        <path d="m0-38 33 19v38L0 38-33-19v-38Z" opacity=".5" />
        <circle r="4" cx="204" cy="-85" fill="#e4d5a1" />
      </g>
    </svg>
    <div ref="host" class="scene-canvas" />
    <nav class="scene-destinations" aria-label="探索网站内容">
      <NuxtLink class="scene-destination destination-articles" to="/blog">
        <span class="destination-dot" aria-hidden="true" />
        <span><strong>文章</strong><small>记录思考与探索</small></span>
      </NuxtLink>
      <NuxtLink class="scene-destination destination-projects" to="/projects">
        <span class="destination-dot" aria-hidden="true" />
        <span><strong>项目</strong><small>查看正在构建的作品</small></span>
      </NuxtLink>
      <NuxtLink class="scene-destination destination-about" to="/about">
        <span class="destination-dot" aria-hidden="true" />
        <span><strong>关于</strong><small>了解这个空间的作者</small></span>
      </NuxtLink>
    </nav>
    <div class="scene-label mono">
      <span class="label-line" />IDEAS IN ORBIT
    </div>
    <div class="scene-controls">
      <span class="mono">{{
        status === "static"
          ? "STATIC VIEW"
          : reducedMotion
            ? "REDUCED MOTION"
            : "ORBITAL STUDY / 706"
      }}</span><button
        v-if="status === 'ready' && !reducedMotion"
        class="scene-toggle"
        :aria-pressed="paused"
        :aria-label="paused ? '播放主视觉' : '暂停主视觉'"
        @click="paused = !paused"
      >
        <UiIcon :name="paused ? 'play' : 'pause'" /><span>{{
          paused ? "播放" : "暂停"
        }}</span></button
      ><span v-else class="scene-static-note">静态视图</span>
    </div>
  </div>
</template>
