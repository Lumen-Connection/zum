// Lê japonês de balão, em pé ou deitado, no aparelho. Modelo manga-ocr, de Maciej Budyś (Apache 2.0).
// Os arquivos chegam prontos na primeira mensagem; daqui não sai nenhum pedido.
let ort, olho, boca, letras;
const LADO = 224, INICIO = 2, FIM = 3;
async function liga(arq) {
  ort = await import(URL.createObjectURL(new Blob([arq['ort.wasm.bundle.min.mjs']], { type: 'text/javascript' })));
  ort.env.wasm.wasmBinary = await arq['ort-wasm-simd-threaded.wasm'].arrayBuffer(); ort.env.wasm.numThreads = 1;
  const abre = async f => ort.InferenceSession.create(new Uint8Array(await arq[f].arrayBuffer()), { executionProviders: ['wasm'] });
  olho = await abre('encoder_model_quantized.onnx'); boca = await abre('decoder_model_quantized.onnx');
  letras = (await arq['vocab.txt'].text()).split(/\r?\n/); ort.env.wasm.wasmBinary = undefined;
}
async function le(img) {
  const de = new OffscreenCanvas(img.width, img.height), cv = new OffscreenCanvas(LADO, LADO), c = cv.getContext('2d'), N = LADO * LADO;
  de.getContext('2d').putImageData(img, 0, 0); c.imageSmoothingQuality = 'high'; c.drawImage(de, 0, 0, LADO, LADO);
  const d = c.getImageData(0, 0, LADO, LADO).data, x = new Float32Array(N * 3);
  for (let i = 0; i < N; i++) x[i] = x[i + N] = x[i + N * 2] = (.299 * d[i * 4] + .587 * d[i * 4 + 1] + .114 * d[i * 4 + 2]) / 127.5 - 1;
  const visto = (await olho.run({ pixel_values: new ort.Tensor('float32', x, [1, 3, LADO, LADO]) })).last_hidden_state, ids = [INICIO]; let soma = 0;
  while (ids.length < 120) {
    const { logits } = await boca.run({ input_ids: new ort.Tensor('int64', BigInt64Array.from(ids, BigInt), [1, ids.length]), encoder_hidden_states: visto }), V = logits.dims[2], u = logits.data.subarray(logits.data.length - V);
    // não repete três letras seguidas que já saíram: é assim que esse modelo evita entrar em círculo
    const [a, b] = ids.slice(-2), veta = new Set(); if (ids.length > 2) for (let i = 2; i < ids.length; i++) if (ids[i - 2] === a && ids[i - 1] === b) veta.add(ids[i]);
    let m = -1, v = -Infinity, e = 0; for (let i = 0; i < V; i++) if (u[i] > v && !veta.has(i)) { v = u[i]; m = i; }
    for (let i = 0; i < V; i++) e += Math.exp(u[i] - v); soma += 1 / e; ids.push(m); if (m === FIM) break;
  }
  return { text: ids.filter(i => i > 4).map(i => letras[i].replace(/^##/, '')).join(''), confidence: soma / (ids.length - 1) * 100 };
}
let pronto;
self.onmessage = async ({ data: { id, arquivos, img } }) => {
  try { await (pronto ??= liga(arquivos)); self.postMessage({ id, r: img ? await le(img) : 1 }); } catch (e) { self.postMessage({ id, erro: String(e?.stack || e) }); }
};
