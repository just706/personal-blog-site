import type { Project } from "~/data/content";
export async function useProjects() {
  const result = await useFetch<Project[]>("/api/projects", {
    default: () => [],
  });
  return {
    ...result,
    data: computed(() =>
      Array.isArray(result.data.value) ? result.data.value : [],
    ),
  };
}
