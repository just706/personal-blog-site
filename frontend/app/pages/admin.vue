<script setup lang="ts">
import type { Article } from "~/data/content";
type Draft = Article & {
  id: number;
  version: number;
  published: boolean;
  archived: boolean;
};
type Editor = Pick<
  Draft,
  "slug" | "title" | "excerpt" | "category" | "body"
> & { tags: string; version: number };
useSeoMeta({ title: "内容工作台 — just706" });
const password = ref("");
const authorization = ref("");
const items = ref<Draft[]>([]);
const selected = ref<number>();
const current = computed(() =>
  items.value.find((item) => item.id === selected.value),
);
const editor = reactive<Editor>({
  slug: "",
  title: "",
  excerpt: "",
  category: "",
  tags: "",
  body: "",
  version: 0,
});
const snapshot = ref("");
const feedback = ref("");
const working = ref(false);
const authenticated = ref(false);
const checking = ref(true);
const preview = ref(false);
const dirty = computed(() => snapshot.value !== JSON.stringify(editor));
function fill(d: Draft) {
  Object.assign(editor, {
    slug: d.slug,
    title: d.title,
    excerpt: d.excerpt,
    category: d.category,
    tags: d.tags.join(", "),
    body: d.body,
    version: d.version,
  });
  selected.value = d.id;
  snapshot.value = JSON.stringify(editor);
}
function newDraft() {
  if (dirty.value && !window.confirm("当前修改尚未保存，确定离开？")) return;
  Object.assign(editor, {
    slug: "",
    title: "",
    excerpt: "",
    category: "",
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
    const token = await $fetch<{ token: string }>("/api/csrf");
    headers["X-XSRF-TOKEN"] = token.token;
  }
  return $fetch<T>(url, { method, body, headers } as Parameters<
    typeof $fetch
  >[1]);
}
function message(error: unknown) {
  const status = (error as { statusCode?: number }).statusCode;
  if (status === 409)
    return "内容发生冲突或网址已被占用。请先复制未保存的内容，再重新载入。";
  if (status === 401 || status === 403) return "身份验证失败或没有作者权限。";
  if (status === 400)
    return "请检查所有字段；网址只能使用小写字母、数字和连字符。";
  return "操作失败，请检查后端和数据库是否运行。输入仍保留在页面中。";
}
async function load(): Promise<boolean> {
  try {
    items.value = await api<Draft[]>("/api/admin/articles");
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
  const id = Number((event.target as HTMLSelectElement).value);
  if (dirty.value && !window.confirm("当前修改尚未保存，确定切换？")) {
    (event.target as HTMLSelectElement).value = String(selected.value || "");
    return;
  }
  try {
    fill(await api<Draft>(`/api/admin/articles/${id}`));
    feedback.value = "";
  } catch (e) {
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
        ? `/api/admin/articles/${selected.value}`
        : "/api/admin/articles",
      selected.value ? "PUT" : "POST",
      body,
    );
    fill(d);
    feedback.value = (await load())
      ? "草稿已保存。"
      : "草稿已保存，但文章列表刷新失败；请稍后重新载入。";
  } catch (e) {
    feedback.value = message(e);
  } finally {
    working.value = false;
  }
}
async function changePublication(action: "publish" | "withdraw") {
  if (!selected.value || dirty.value) {
    feedback.value = "请先保存当前草稿。";
    return;
  }
  working.value = true;
  try {
    await api(`/api/admin/articles/${selected.value}/${action}`, "POST", {
      version: editor.version,
    });
    const refreshed = await load();
    const result = action === "publish" ? "文章已发布。" : "文章已撤回。";
    feedback.value = refreshed
      ? result
      : result + "文章列表刷新失败；请稍后重新载入。";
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
  if (action === "archive" && !window.confirm("归档会撤回公开文章，确定归档？"))
    return;
  working.value = true;
  try {
    const result = await api<Draft>(
      `/api/admin/articles/${selected.value}/${action}`,
      "POST",
      { version: editor.version },
    );
    fill(result);
    const refreshed = await load();
    feedback.value =
      (action === "archive"
        ? "文章已归档。"
        : "文章已恢复为草稿，需要重新发布。") +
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
      <p class="eyebrow">CONTENT STUDIO</p>
      <h1>内容工作台<span class="accent">。</span></h1>
      <p>管理文章草稿与发布。</p>
      <NuxtLink class="text-link" to="/admin-projects"
        >管理项目 <UiIcon
      /></NuxtLink>
    </header>
    <div v-if="checking" class="sample-notice">正在检查作者身份…</div>
    <div v-else-if="!authenticated" class="sample-notice">
      <p>
        请使用作者身份登录。GitHub
        登录需要先配置授权；本地密码仅用于显式启用的开发模式。
      </p>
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
          >选择文章
          <select :value="selected || ''" @change="choose">
            <option value="" disabled>选择文章</option>
            <option v-for="item in items" :key="item.id" :value="item.id">
              {{ item.title
              }}{{
                item.archived
                  ? " · 已归档"
                  : item.published
                    ? " · 已发布"
                    : " · 草稿"
              }}
            </option>
          </select></label
        ><button class="button small" @click="newDraft">新建文章</button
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
              @click="changePublication('publish')"
            >
              发布更新</button
            ><button
              class="button small"
              :disabled="working || !selected"
              @click="changePublication('withdraw')"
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
          <label for="slug">文章网址（英文）</label
          ><input id="slug" v-model="editor.slug" maxlength="160" />
          <label for="title">标题</label
          ><input id="title" v-model="editor.title" maxlength="200" />
          <label for="excerpt">摘要</label
          ><input id="excerpt" v-model="editor.excerpt" maxlength="500" />
          <label for="category">分类</label
          ><input id="category" v-model="editor.category" maxlength="100" />
          <label for="tags">标签（英文逗号分隔）</label
          ><input id="tags" v-model="editor.tags" />
          <label for="body">正文 · Markdown</label
          ><textarea id="body" v-model="editor.body" spellcheck="false" />
          <MediaUpload
            :authorization="authorization"
            @insert="editor.body += '\n\n![图片](' + $event + ')\n'"
          />
        </div>
        <div v-else class="editor-preview">
          <h2>{{ editor.title }}</h2>
          <DraftPreview :source="editor.body" :authorization="authorization" />
        </div>
      </div>
    </template>
    <MediaLibrary v-if="authenticated" :authorization="authorization" />
    <p class="save-feedback" role="status">{{ feedback }}</p>
  </div>
</template>
