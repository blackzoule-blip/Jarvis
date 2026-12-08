// Minimal Cloudflare Worker proxy: the app talks to this, and only this holds the real provider keys.
// Secrets (wrangler secret put ...): APP_TOKEN, GROQ_API_KEY, FISH_API_KEY
// In the app: set "Proxy base URL" to https://<worker>/groq (Groq) and https://<worker>/fish (Fish Audio),
// and type APP_TOKEN into the key field. Rotate APP_TOKEN if it leaks; add per-user auth and rate limits for public apps.
export default {
  async fetch(request, env) {
    const auth = request.headers.get("Authorization") || "";
    if (!env.APP_TOKEN || auth !== `Bearer ${env.APP_TOKEN}`) return new Response("Unauthorized", { status: 401 });
    const url = new URL(request.url);
    let target, key;
    if (url.pathname.startsWith("/groq/")) {
      target = "https://api.groq.com/openai/v1/" + url.pathname.slice(6) + url.search; key = env.GROQ_API_KEY;
    } else if (url.pathname.startsWith("/fish/")) {
      target = "https://api.fish.audio/" + url.pathname.slice(6) + url.search; key = env.FISH_API_KEY;
    } else return new Response("Not found", { status: 404 });
    const headers = new Headers(request.headers);
    headers.set("Authorization", `Bearer ${key}`);
    headers.delete("host");
    return fetch(target, { method: request.method, headers, body: ["GET", "HEAD"].includes(request.method) ? undefined : request.body });
  },
};
