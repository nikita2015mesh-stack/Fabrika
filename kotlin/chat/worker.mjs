// Cloudflare Worker. Both secrets are supplied by the deployment environment.
export default {
  async fetch(request, env) {
    const error = status => new Response(null, { status })
    if (request.method !== "POST") return error(405)
    if (!env.OPENAI_API_KEY || !(env.GAME_TOKEN?.length >= 32)) return error(503)
    if (request.headers.get("Authorization") !== "Bearer " + env.GAME_TOKEN) return error(401)
    if (Number(request.headers.get("Content-Length")) > 3500000) return error(413)
    const data = await request.json().catch(() => null)
    if (!data || typeof data.text !== "string" || !data.text.trim() || data.text.length > 6000 ||
        !Array.isArray(data.history) || data.history.length > 12 || data.history.length % 2 ||
        data.history.some(s => typeof s !== "string" || s.length > 24000)) return error(400)

    const input = data.history.map((content, i) => ({ role: i % 2 ? "assistant" : "user", content }))
    const content = [{ type: "input_text", text: data.text }]
    if (data.photo != null) {
      if (typeof data.photo !== "string" || data.photo.length > 3000000 ||
          !data.photo.startsWith("/9j/") || !/^[A-Za-z0-9+/]+=*$/.test(data.photo)) return error(400)
      content.push({ type: "input_image", image_url: "data:image/jpeg;base64," + data.photo })
    }
    input.push({ role: "user", content })
    try {
      const result = await fetch("https://api.openai.com/v1/responses", {
        method: "POST",
        headers: { Authorization: "Bearer " + env.OPENAI_API_KEY, "Content-Type": "application/json" },
        body: JSON.stringify({ model: env.MODEL || "gpt-4.1-mini", input, store: false, max_output_tokens: 1500 })
      })
      if (!result.ok) return error(result.status === 429 ? 429 : 502)
      const body = await result.json()
      const reply = body.output.flatMap(item => item.content || [])
        .map(part => part.text || part.refusal).filter(Boolean).join("\n")
      return reply ? Response.json({ reply }, { headers: { "Cache-Control": "no-store" } }) : error(502)
    } catch {
      return error(502)
    }
  }
}
