<script setup lang="ts">
const props = defineProps<{ authorization: string }>();
type Item = {
  id: string;
  name: string;
  contentType: string;
  size: number;
  inUse: boolean;
};
const items = ref<Item[]>([]);
const previews = ref<Record<string, string>>({});
const open = ref(false);
const trash = ref(false);
const feedback = ref("");
const busy = ref(false);
let generation = 0;
function clear(values: Record<string, string>) {
  for (const value of Object.values(values)) URL.revokeObjectURL(value);
}
function headers(): Record<string, string> {
  return props.authorization ? { Authorization: props.authorization } : {};
}
async function refresh() {
  const turn = ++generation;
  busy.value = true;
  try {
    const list = await $fetch<Item[]>(
      trash.value ? "/api/admin/media/trash" : "/api/admin/media",
      {
        headers: headers(),
      },
    );
    const images: Record<string, string> = {};
    await Promise.all(
      (trash.value ? [] : list).map(async (item) => {
        try {
          const blob = await $fetch<Blob>(`/api/admin/media/${item.id}`, {
            headers: headers(),
            responseType: "blob",
          });
          images[item.id] = URL.createObjectURL(blob);
        } catch {
          /* 图片读取失败时保留文字信息。 */
        }
      }),
    );
    if (turn !== generation) {
      clear(images);
      return;
    }
    clear(previews.value);
    previews.value = images;
    items.value = list;
    feedback.value = "";
  } catch {
    feedback.value = "媒体库加载失败，请稍后重试。";
  } finally {
    if (turn === generation) busy.value = false;
  }
}
async function restore(item: Item) {
  busy.value = true;
  try {
    const token = await $fetch<{ token: string }>("/api/csrf");
    await $fetch(`/api/admin/media/${item.id}/restore`, {
      method: "POST",
      headers: { ...headers(), "X-XSRF-TOKEN": token.token },
    });
    await refresh();
    feedback.value = "图片已恢复到媒体库，仍需发布引用它的内容才会公开。";
  } catch (error) {
    feedback.value =
      (error as { statusCode?: number }).statusCode === 409
        ? "图片文件缺失或大小不符，无法恢复。"
        : "恢复失败，请稍后重试。";
  } finally {
    busy.value = false;
  }
}
async function remove(item: Item) {
  if (!window.confirm(`移除“${item.name}”？请先保存所有编辑中的文章和项目。`))
    return;
  busy.value = true;
  try {
    const token = await $fetch<{ token: string }>("/api/csrf");
    await $fetch(`/api/admin/media/${item.id}`, {
      method: "DELETE",
      headers: { ...headers(), "X-XSRF-TOKEN": token.token },
    });
    await refresh();
    feedback.value = "图片已移至回收状态，文件暂时保留。";
  } catch (error) {
    feedback.value =
      (error as { statusCode?: number }).statusCode === 409
        ? "图片仍被已保存的草稿或公开内容引用，无法移除。"
        : "移除失败，请稍后重试。";
  } finally {
    busy.value = false;
  }
}
onBeforeUnmount(() => {
  generation++;
  clear(previews.value);
});
</script>
<template>
  <section class="snapshot">
    <button
      class="button small"
      @click="
        open = !open;
        if (open) refresh();
      "
    >
      {{ open ? "收起媒体库" : "打开媒体库" }}
    </button>
    <div v-if="open">
      <div>
        <button
          class="button small"
          :aria-pressed="!trash"
          :disabled="busy"
          @click="
            trash = false;
            refresh();
          "
        >
          媒体库
        </button>
        <button
          class="button small"
          :aria-pressed="trash"
          :disabled="busy"
          @click="
            trash = true;
            refresh();
          "
        >
          回收站
        </button>
      </div>
      <p class="quiet-note">
        移除前请先保存所有正在编辑的内容。已保存草稿或公开内容引用的图片无法移除；移除后文件暂时保留。
      </p>
      <button class="button small" :disabled="busy" @click="refresh">
        刷新
      </button>
      <p role="status">{{ feedback }}</p>
      <p v-if="!busy && !items.length && !feedback">
        {{ trash ? "回收站为空。" : "暂无图片。" }}
      </p>
      <ul>
        <li v-for="item in items" :key="item.id">
          <img
            v-if="previews[item.id]"
            :src="previews[item.id]"
            :alt="item.name"
            style="
              width: 60px;
              height: 60px;
              object-fit: contain;
              vertical-align: middle;
            "
          />
          <span
            >{{ item.name }} · {{ Math.ceil(item.size / 1024) }} KB ·
            {{
              trash ? "已移除" : item.inUse ? "使用中" : "未被已保存内容引用"
            }}</span
          >
          <button
            class="button small"
            v-if="!trash"
            :disabled="busy || item.inUse"
            @click="remove(item)"
          >
            移除
          </button>
          <button
            v-else
            class="button small"
            :disabled="busy"
            @click="restore(item)"
          >
            恢复
          </button>
        </li>
      </ul>
    </div>
  </section>
</template>
