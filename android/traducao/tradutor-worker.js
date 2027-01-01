// Tradução para português do Brasil no aparelho. Modelo OPUS-MT en-ROMANCE (Helsinki-NLP, Apache 2.0).
// Com um pacote de idioma, um segundo modelo ('de/') leva a fala até o inglês antes.
// Todos os arquivos chegam prontos na primeira mensagem; daqui não sai nenhum pedido.
let motor;
async function liga(arq) {
  const url = (b, tipo) => URL.createObjectURL(new Blob([b], { type: tipo })), original = self.fetch.bind(self);
  self.fetch = async (u, o) => { u = String(u?.url || u); if (u.startsWith('blob:')) return original(u, o); const p = u.split(/[?#]/)[0].split('/'), b = arq[(u.includes('/modelo/de/') ? 'de/' : 'enpt/') + p.pop()]; return b ? new Response(b, { status: 200, headers: { 'content-length': b.size, 'content-type': 'application/octet-stream' } }) : new Response('', { status: 404 }); };
  const ort = url(arq['ort.wasm.bundle.min.mjs'], 'text/javascript');
  const { pipeline, env } = await import(url((await arq['transformers.web.min.js'].text()).replace('"./ort.wasm.bundle.min.mjs"', `"${ort}"`), 'text/javascript'));
  env.allowRemoteModels = false; env.allowLocalModels = true; env.localModelPath = '/modelo/'; env.useBrowserCache = false; env.useWasmCache = false;
  env.backends.onnx.wasm.wasmPaths = undefined; env.backends.onnx.wasm.wasmBinary = await arq['ort-wasm-simd-threaded.wasm'].arrayBuffer(); env.backends.onnx.wasm.numThreads = 1;
  const o = { dtype: 'q8', device: 'wasm' }, pt = await pipeline('translation', 'enpt', o), de = arq['de/config.json'] && await pipeline('translation', 'de', o);
  // carregado: solta as cópias dos arquivos, que são a maior parte da memória
  arq = {}; env.backends.onnx.wasm.wasmBinary = undefined; return { pt, de };
}
self.onmessage = async ({ data: { id, ts, arquivos, de } }) => {
  try {
    const m = await (motor ??= liga(arquivos)), r = []; arquivos = null;
    // japonês diz muito em poucas letras: a folga é maior
    for (const x of ts) r.push((await (de ? m.de(x, { num_beams: 1, max_new_tokens: 24 + x.length * 2 }) : m.pt('>>pt_br<< ' + x, { num_beams: 1, max_new_tokens: 20 + x.length })))[0].translation_text);
    self.postMessage({ id, r });
  } catch (e) { motor = null; self.postMessage({ id, erro: String(e?.stack || e) }); }
};
