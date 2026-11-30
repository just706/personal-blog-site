import type { Article } from "~/data/content";

export async function useArticles() {
  const result = await useFetch<{ items: Article[] }>("/api/articles", {
    query: { size: 3 },
  });
  return { ...result, data: computed(() => result.data.value?.items ?? []) };
}
