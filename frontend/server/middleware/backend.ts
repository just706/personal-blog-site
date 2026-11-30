export default defineEventHandler(async (event) => {
  const path = event.path.split("?")[0] || "";
  if (
    !path.startsWith("/api/") &&
    !path.startsWith("/oauth2/") &&
    !path.startsWith("/login/")
  )
    return;
  const base = useRuntimeConfig(event).backendInternalUrl.replace(/\/$/, "");
  try {
    return await proxyRequest(event, base + event.path);
  } catch (error) {
    const status = (error as { statusCode?: number }).statusCode;
    if (status !== 502) throw error;
    setResponseStatus(event, 503);
    return { error: "backend_unavailable" };
  }
});
