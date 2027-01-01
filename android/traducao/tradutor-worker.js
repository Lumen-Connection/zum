// Tradução inglês -> português do Brasil no aparelho. Modelo OPUS-MT en-ROMANCE (Helsinki-NLP, Apache 2.0).
// Todos os arquivos chegam prontos na primeira mensagem; daqui não sai nenhum pedido.
let motor;
async function liga(arq) {
  const url = (b, tipo) => URL.createObjectURL(new Blob([b], { type: tipo })), original = self.fetch.bind(self);
  self.fetch = async (u, o) => { u = String(u?.url || u); if (u.startsWith('blob:')) return original(u, o); const b = arq[u.split(/[?#]/)[0].split('/').pop()]; return b ? new Response(b, { status: 200, headers: { 'content-length': b.size, 'content-type': 'application/octet-stream' } }) : new Response('', { status: 404 }); };
  const ort = url(arq['ort.wasm.bundle.min.mjs'], 'text/javascript');
  const { pipeline, env } = await import(url((await arq['transformers.web.min.js'].text()).replace('"./ort.wasm.bundle.min.mjs"', `"${ort}"`), 'text/javascript'));
  env.allowRemoteModels = false; env.allowLocalModels = true; env.localModelPath = '/modelo/'; env.useBrowserCache = false; env.useWasmCache = false;
  env.backends.onnx.wasm.wasmPaths = undefined; env.backends.onnx.wasm.wasmBinary = await arq['ort-wasm-simd-threaded.wasm'].arrayBuffer(); env.backends.onnx.wasm.numThreads = 1;
  const t = await pipeline('translation', 'enpt', { dtype: 'q8', device: 'wasm' });
  // carregado: solta as cópias dos arquivos, que são a maior parte da memória
  arq = {}; env.backends.onnx.wasm.wasmBinary = undefined; return t;
}
self.onmessage = async ({ data: { id, ts, arquivos } }) => {
  try {
    const t = await (motor ??= liga(arquivos)), r = []; arquivos = null;
    for (const x of ts) r.push((await t('>>pt_br<< ' + x, { num_beams: 1, max_new_tokens: 20 + x.length }))[0].translation_text);
    self.postMessage({ id, r });
  } catch (e) { motor = null; self.postMessage({ id, erro: String(e?.stack || e) }); }
};
