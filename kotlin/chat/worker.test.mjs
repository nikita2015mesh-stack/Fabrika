import assert from "node:assert/strict"
import worker from "./worker.mjs"

const env = { GAME_TOKEN: "a".repeat(32), OPENAI_API_KEY: "test" }
function send(body, token = env.GAME_TOKEN) {
  return worker.fetch(new Request("https://example.org/", {
    method: "POST", headers: { Authorization: "Bearer " + token }, body: JSON.stringify(body)
  }), env)
}

let calls = 0
globalThis.fetch = async (url, opts) => {
  calls++
  assert.equal(url, "https://api.openai.com/v1/responses")
  const {input, store} = JSON.parse(opts.body)
  assert.equal(store, false)
  assert.deepEqual(input.map(x => x.role), ["user", "assistant", "user"])
  assert.equal(input[2].content[1].image_url, "data:image/jpeg;base64,/9j/AAAA")
  return Response.json({output: [{type:"message",content:[{type:"output_text",text:"Ответ"}]}]})
}
const body = {history:["Привет","Привет!"],text:"Что это?",photo:"/9j/AAAA"}
assert.equal((await send(body, "13579")).status, 401)
assert.equal((await send({...body,history:["a"]})).status, 400)
assert.equal((await send({...body,photo:"bad"})).status, 400)
assert.equal((await (await send(body)).json()).reply, "Ответ")
assert.equal(calls, 1)
globalThis.fetch = async () => new Response(null, {status:429})
assert.equal((await send(body)).status, 429)
console.log("Chat worker tests passed")
