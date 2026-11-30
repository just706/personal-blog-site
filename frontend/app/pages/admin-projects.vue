<script setup lang="ts">
import type { Project } from "~/data/content";
type Draft = Project & {
  id: number;
  version: number;
  published: boolean;
  archived: boolean;
};
type Editor = Omit<Project, "tags"> & { tags: string; version: number };
useSeoMeta({ title: "项目工作台 — just706" });
const password = ref("");
const authorization = ref("");
const checking = ref(true);
const authenticated = ref(false);
const items = ref<Draft[]>([]);
const selected = ref<number>();
const current = computed(() =>
  items.value.find((item) => item.id === selected.value),
);
const feedback = ref("");
const working = ref(false);
const preview = ref(false);
const editor = reactive<Editor>({
  slug: "",
  name: "",
  subtitle: "",
  description: "",
  status: "",
  number: "",
  tags: "",
  body: "",
  version: 0,
});
const snapshot = ref("");
const dirty = computed(() => snapshot.value !== JSON.stringify(editor));
function fill(d: Draft) {
  Object.assign(editor, {
    slug: d.slug,
    name: d.name,
    subtitle: d.subtitle,
    description: d.description,
    status: d.status,
    number: d.number,
    tags: d.tags.join(", "),
    body: d.body,
    version: d.version,
  });
  selected.value = d.id;
  snapshot.value = JSON.stringify(editor);
}
function reset() {
  if (dirty.value && !window.confirm("当前修改尚未保存，确定离开？")) return;
  Object.assign(editor, {
    slug: "",
    name: "",
    subtitle: "",
    description: "",
    status: "",
    number: "",
    tags: "",
    body: "",
    version: 0,
  });
  selected.value = undefined;
  snapshot.value = JSON.stringify(editor);
  feedback.value = "";
}
async function api<T>(url: string, method = "GET", body?: unknown): Promise<T> {
  const headers: Record<string, string> = {};
  if (authorization.value) headers.Authorization = authorization.value;
  if (method !== "GET") {
    const csrf = await $fetch<{ token: string }>("/api/csrf");
    headers["X-XSRF-TOKEN"] = csrf.token;
  }
  return $fetch<T>(url, { method, body, headers } as Parameters<
    typeof $fetch
  >[1]);
}
function message(e: unknown) {
  const code = (e as { statusCode?: number }).statusCode;
  if (code === 409)
    return "内容发生冲突或网址已被占用，请复制未保存的内容后重新载入。";
  if (code === 401 || code === 403) return "身份验证失败或没有作者权限。";
  if (code === 400) return "请检查所有字段和网址格式。";
  return "操作失败，请检查后端和数据库。输入仍保留在页面中。";
}
async function load(): Promise<boolean> {
  try {
    items.value = await api<Draft[]>("/api/admin/projects");
    authenticated.value = true;
    feedback.value = "";
    return true;
  } catch (e) {
    feedback.value = message(e);
    return false;
  }
}
async function login() {
  authorization.value = `Basic ${btoa(`author:${password.value}`)}`;
  password.value = "";
  await load();
}
async function choose(event: Event) {
  const target = event.target as HTMLSelectElement;
  if (dirty.value && !window.confirm("当前修改尚未保存，确定切换？")) {
    target.value = String(selected.value || "");
    return;
  }
  try {
    fill(await api<Draft>(`/api/admin/projects/${Number(target.value)}`));
    feedback.value = "";
  } catch (e) {
    target.value = String(selected.value || "");
    feedback.value = message(e);
  }
}
async function save() {
  working.value = true;
  try {
    const body = {
      ...editor,
      tags: editor.tags
        .split(",")
        .map((x) => x.trim())
        .filter(Boolean),
    };
    const d = await api<Draft>(
      selected.value
        ? `/api/admin/projects/${selected.value}`
        : "/api/admin/projects",
      selected.value ? "PUT" : "POST",
      body,
    );
    fill(d);
    feedback.value = (await load())
      ? "项目草稿已保存。"
      : "项目草稿已保存，但列表刷新失败。";
  } catch (e) {
    feedback.value = message(e);
  } finally {
    working.value = false;
  }
}
async function change(action: "publish" | "withdraw") {
  if (!selected.value || dirty.value) {
    feedback.value = "请先保存当前草稿。";
    return;
  }
  working.value = true;
  try {
    await api(`/api/admin/projects/${selected.value}/${action}`, "POST", {
      version: editor.version,
    });
    const refreshed = await load();
    feedback.value =
      (action === "publish" ? "项目已发布。" : "项目已撤回。") +
      (refreshed ? "" : "列表刷新失败。");
  } catch (e) {
    feedback.value = message(e);
  } finally {
    working.value = false;
  }
}
async function changeArchive(action: "archive" | "restore") {
  if (!selected.value || dirty.value) {
    feedback.value = "请先保存当前草稿。";
    return;
  }
  if (action === "archive" && !window.confirm("归档会撤回公开项目，确定归档？"))
    return;
  working.value = true;
  try {
    const result = await api<Draft>(
      `/api/admin/projects/${selected.value}/${action}`,
      "POST",
      { version: editor.version },
    );
    fill(result);
    const refreshed = await load();
    feedback.value =
      (action === "archive"
        ? "项目已归档。"
        : "项目已恢复为草稿，需要重新发布。") +
      (refreshed ? "" : "列表刷新失败。");
  } catch (e) {
    feedback.value = message(e);
  } finally {
    working.value = false;
  }
}
function beforeUnload(event: BeforeUnloadEvent) {
  if (authenticated.value && dirty.value) {
    event.preventDefault();
    event.returnValue = "";
  }
}
onMounted(async () => {
  snapshot.value = JSON.stringify(editor);
  window.addEventListener("beforeunload", beforeUnload);
  await load();
  checking.value = false;
});
onBeforeUnmount(() => window.removeEventListener("beforeunload", beforeUnload));
onBeforeRouteLeave(
  () =>
    !authenticated.value ||
    !dirty.value ||
    window.confirm("当前修改尚未保存，确定离开？"),
);
</script>
<template>
  <div class="wrap page admin-page">
    <header class="page-heading">
      <p class="eyebrow">PROJECT STUDIO</p>
      <h1>项目工作台<span class="accent">。</span></h1>
      <p>整理项目草稿并发布。</p>
      <NuxtLink class="text-link" to="/admin">管理文章 <UiIcon /></NuxtLink>
    </header>
    <div v-if="checking" class="sample-notice">正在检查作者身份…</div>
    <div v-else-if="!authenticated" class="sample-notice">
      <p>请使用作者身份登录。</p>
      <a class="text-link" href="/oauth2/authorization/github"
        >使用 GitHub 登录</a
      >
      <form @submit.prevent="login">
        <label
          >本地开发密码
          <input
            v-model="password"
            type="password"
            autocomplete="current-password"
            required /></label
        ><button class="button small">登录</button>
      </form>
    </div>
    <template v-else>
      <div class="admin-toolbar">
        <label
          >选择项目
          <select :value="selected || ''" @change="choose">
            <option value="" disabled>选择项目</option>
            <option v-for="item in items" :key="item.id" :value="item.id">
              {{ item.name
              }}{{
                item.archived
                  ? " · 已归档"
                  : item.published
                    ? " · 已发布"
                    : " · 草稿"
              }}
            </option>
          </select></label
        ><button class="button small" @click="reset">新建项目</button
        ><span>{{ dirty ? "有未保存的修改" : "已保存" }}</span>
      </div>
      <div class="editor-panel">
        <div class="editor-top">
          <div class="editor-tabs">
            <button @click="preview = false">Markdown 编辑</button
            ><button @click="preview = true">阅读预览</button>
          </div>
          <div class="editor-actions">
            <button class="button small" :disabled="working" @click="save">
              保存草稿</button
            ><button
              class="button primary small"
              :disabled="working || !selected || current?.archived"
              @click="change('publish')"
            >
              发布更新</button
            ><button
              class="button small"
              :disabled="working || !selected"
              @click="change('withdraw')"
            >
              撤回
            </button>
            <button
              class="button small"
              :disabled="working || !selected"
              @click="changeArchive(current?.archived ? 'restore' : 'archive')"
            >
              {{ current?.archived ? "恢复草稿" : "归档" }}
            </button>
          </div>
        </div>
        <div v-if="!preview" class="editor-fields">
          <label for="project-slug">项目网址（英文）</label
          ><input
            id="project-slug"
            v-model="editor.slug"
            maxlength="160"
          /><label for="project-name">项目名称</label
          ><input
            id="project-name"
            v-model="editor.name"
            maxlength="200"
          /><label for="project-subtitle">副标题</label
          ><input
            id="project-subtitle"
            v-model="editor.subtitle"
            maxlength="300"
          /><label for="project-description">简介</label
          ><input
            id="project-description"
            v-model="editor.description"
            maxlength="500"
          /><label for="project-status">项目状态</label
          ><input
            id="project-status"
            v-model="editor.status"
            maxlength="100"
          /><label for="project-number">展示编号</label
          ><input
            id="project-number"
            v-model="editor.number"
            maxlength="20"
          /><label for="project-tags">标签（英文逗号分隔）</label
          ><input id="project-tags" v-model="editor.tags" /><label
            for="project-body"
            >正文 · Markdown</label
          ><textarea
            id="project-body"
            v-model="editor.body"
            spellcheck="false"
          />
          <MediaUpload
            :authorization="authorization"
            @insert="editor.body += '\n\n![图片](' + $event + ')\n'"
          />
        </div>
        <div v-else class="editor-preview">
          <h2>{{ editor.name }}</h2>
          <DraftPreview :source="editor.body" :authorization="authorization" />
        </div>
      </div>
    </template>
    <MediaLibrary v-if="authenticated" :authorization="authorization" />
    <p class="save-feedback" role="status">{{ feedback }}</p>
  </div>
</template>
