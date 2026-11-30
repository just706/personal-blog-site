<script setup lang="ts">
const host = ref<HTMLElement>();
const failed = ref(false);
let cleanup: (() => void) | undefined;
onMounted(async () => {
  const element = host.value!;
  let disposed = false;
  cleanup = () => {
    disposed = true;
  };
  try {
    const T = await import("three");
    if (disposed) return;
    const scene = new T.Scene();
    const camera = new T.OrthographicCamera(-5.2, 5.2, 4.2, -4.2, 0.1, 100);
    camera.position.set(8, 7, 9);
    camera.lookAt(0, 1.1, 0);
    const renderer = new T.WebGLRenderer({ alpha: true, antialias: true });
    renderer.setPixelRatio(Math.min(window.devicePixelRatio, 1.5));
    renderer.outputColorSpace = T.SRGBColorSpace;
    renderer.domElement.setAttribute("aria-hidden", "true");
    element.appendChild(renderer.domElement);
    const room = new T.Group();
    scene.add(room);
    const box = (
      w: number,
      h: number,
      d: number,
      color: number,
      x: number,
      y: number,
      z: number,
    ) => {
      const mesh = new T.Mesh(
        new T.BoxGeometry(w, h, d),
        new T.MeshStandardMaterial({ color, roughness: 0.85 }),
      );
      mesh.position.set(x, y, z);
      room.add(mesh);
      return mesh;
    };
    box(6.5, 0.25, 5.4, 0xb98f69, 0, -0.15, 0);
    box(6.5, 0.08, 5.4, 0xd8b28c, 0, 0, 0);
    box(0.18, 4.2, 5.4, 0xf6e6d3, -3.2, 2.1, 0);
    box(6.5, 4.2, 0.18, 0xefd7c0, 0, 2.1, -2.6);
    // Window and framed view.
    box(2.05, 1.55, 0.08, 0xc98d5e, 0.45, 2.75, -2.47);
    box(1.85, 1.35, 0.06, 0xb9d8e3, 0.45, 2.75, -2.41);
    box(0.07, 1.35, 0.04, 0xfff9f2, 0.45, 2.75, -2.36);
    box(1.85, 0.07, 0.04, 0xfff9f2, 0.45, 2.75, -2.36);
    // Bookshelf and books.
    box(0.95, 2.55, 1.35, 0x8fa7d6, -2.55, 1.3, -0.9);
    for (const y of [0.48, 1.15, 1.82, 2.45])
      box(1.02, 0.09, 1.42, 0xe3b99b, -2.52, y, -0.9);
    const colors = [0xf08a6b, 0xffd27a, 0xc8b6ff, 0x75aa99, 0xf3e7d8];
    for (let shelf = 0; shelf < 3; shelf++)
      for (let i = 0; i < 5; i++)
        box(
          0.35,
          0.45,
          0.16,
          colors[(i + shelf) % colors.length]!,
          -2.45,
          0.73 + shelf * 0.67,
          -1.42 + i * 0.25,
        );
    // Desk, screen and chair.
    box(2.65, 0.16, 1.2, 0xc98d5e, 0.7, 1.3, -1.4);
    for (const x of [-0.4, 1.8])
      for (const z of [-1.85, -0.95])
        box(0.12, 1.25, 0.12, 0xa26c43, x, 0.65, z);
    box(1.2, 0.8, 0.12, 0x31354e, 0.55, 1.93, -1.72);
    box(1.05, 0.65, 0.03, 0x28374a, 0.55, 1.93, -1.64);
    for (let i = 0; i < 4; i++)
      box(
        0.55 - i * 0.06,
        0.025,
        0.02,
        i % 2 ? 0xc8b6ff : 0x7ce0d3,
        0.46 - i * 0.03,
        2.12 - i * 0.12,
        -1.61,
      );
    box(0.15, 0.25, 0.16, 0x656b79, 0.55, 1.42, -1.72);
    box(0.9, 0.12, 0.9, 0xc98d5e, 0.7, 0.72, 0.12);
    box(0.9, 1, 0.12, 0x8fa7d6, 0.7, 1.2, 0.54);
    for (const x of [0.35, 1.05])
      for (const z of [-0.2, 0.43]) box(0.09, 0.7, 0.09, 0xa26c43, x, 0.35, z);
    // Rug, plant, and message board.
    const rug = new T.Mesh(
      new T.CylinderGeometry(1.05, 1.05, 0.025, 40),
      new T.MeshStandardMaterial({ color: 0x9dcbb6, roughness: 1 }),
    );
    rug.position.set(-0.5, 0.06, 0.65);
    room.add(rug);
    box(0.48, 0.45, 0.48, 0xe7c9b0, 2.35, 0.25, 0.65);
    for (const [x, y, z] of [
      [2.35, 0.85, 0.65],
      [2.12, 0.7, 0.6],
      [2.55, 0.72, 0.7],
    ] as const) {
      const leaf = new T.Mesh(
        new T.SphereGeometry(0.26, 12, 8),
        new T.MeshStandardMaterial({ color: 0x6faf7e }),
      );
      leaf.scale.set(0.75, 1.5, 0.7);
      leaf.position.set(x, y, z);
      room.add(leaf);
    }
    box(0.12, 1.05, 1.25, 0xc98d5e, -3.07, 2.85, 0.95);
    box(0.05, 0.86, 1.06, 0xfff9f2, -2.99, 2.85, 0.95);
    box(0.03, 0.16, 0.3, 0xf08a6b, -2.95, 3.02, 0.75);
    box(0.03, 0.19, 0.28, 0xffd27a, -2.95, 2.75, 1.13);
    scene.add(new T.HemisphereLight(0xffffff, 0x9a86a6, 2.5));
    const light = new T.DirectionalLight(0xffffff, 2.4);
    light.position.set(4, 8, 5);
    scene.add(light);
    const render = () => {
      if (!disposed) renderer.render(scene, camera);
    };
    const resize = new ResizeObserver(() => {
      const { width, height } = element.getBoundingClientRect();
      if (!width || !height) return;
      const aspect = width / height;
      camera.left = -4.3 * aspect;
      camera.right = 4.3 * aspect;
      camera.top = 4.3;
      camera.bottom = -4.3;
      camera.updateProjectionMatrix();
      renderer.setSize(width, height);
      render();
    });
    resize.observe(element);
    cleanup = () => {
      disposed = true;
      resize.disconnect();
      scene.traverse((object) => {
        const mesh = object as import("three").Mesh;
        mesh.geometry?.dispose();
        const materials = Array.isArray(mesh.material)
          ? mesh.material
          : [mesh.material];
        materials.forEach((material) => material?.dispose());
      });
      renderer.dispose();
      renderer.domElement.remove();
    };
  } catch {
    failed.value = true;
  }
});
onBeforeUnmount(() => cleanup?.());
</script>
<template>
  <div class="room-scene">
    <div ref="host" class="room-canvas" />
    <div v-if="failed" class="room-fallback">欢迎来到 just706 的工作室</div>
    <nav class="room-links" aria-label="探索工作室">
      <NuxtLink to="/projects"><span>⌘</span> 项目</NuxtLink>
      <NuxtLink to="/blog"><span>▤</span> 文章</NuxtLink>
      <NuxtLink to="/about"><span>✳</span> 关于</NuxtLink>
    </nav>
  </div>
</template>
