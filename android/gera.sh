#!/usr/bin/env bash
# Gera Zum.apk. Precisa de ANDROID_HOME (build-tools 36.0.0, platform android-36) e JDK 17.
set -euo pipefail
cd "$(dirname "$0")"
SDK=$(cygpath -m "$ANDROID_HOME"); BT=$SDK/build-tools/36.0.0; J=$SDK/platforms/android-36/android.jar
# Transformers.js não fica no repositório: um nome de classe dele parece chave de API para a proteção do GitHub.
# Baixa a versão oficial uma vez, confere o conteúdo e aponta para o ONNX Runtime local, porque o app traduz sem internet.
TJ=traducao/transformers.web.min.js
if [ ! -f $TJ ]; then
  curl -sfL -o $TJ.tmp https://cdn.jsdelivr.net/npm/@huggingface/transformers@4.4.0/dist/transformers.web.min.js
  echo "7e3daf9b01dc987c4470fb3809d1553601a20c55b1c555dca0640f1dccd42fd1 *$TJ.tmp" | sha256sum -c --quiet -
  sed 's#"onnxruntime-web/webgpu"#"./ort.wasm.bundle.min.mjs"#' $TJ.tmp > $TJ.novo; rm $TJ.tmp; mv $TJ.novo $TJ
fi
rm -rf obra; mkdir -p obra/{assets,cls,gen}
cp ../leitor/{index.html,detector.js,texto.js,tradutor.js,temas.js,capas.js,app.js,lexend.woff2} exemplos/* traducao/* obra/assets/; cp unrar/license.txt obra/assets/licenca-unrar.txt; cp licenca-lexend.txt obra/assets/
sed -i 's|<script src="tradutor.js">|<script>window.TRADUCAO="./"</script>\n&|' obra/assets/index.html
# o app não tem internet: o link das fontes do Google sai (elas só servem aos exemplos desenhados na hora)
sed -i '/^<link.*fonts.googleapis.com/d' obra/assets/index.html
"$BT/aapt2.exe" compile --dir res -o obra/res.zip
"$BT/aapt2.exe" link -o obra/base.apk -I "$J" --manifest AndroidManifest.xml --java obra/gen -A obra/assets --auto-add-overlay obra/res.zip
javac -nowarn -encoding UTF-8 --release 11 -cp "$J" -d obra/cls $(find src obra/gen -name '*.java')
java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 26 --lib "$J" --output obra $(find obra/cls -name '*.class')
cp -r lib obra/lib; (cd obra && jar uf base.apk classes.dex lib)
"$BT/zipalign.exe" -f -p 4 obra/base.apk obra/alinhado.apk
# A mesma chave precisa assinar as próximas versões, senão o celular recusa a atualização.
# chave/ fica fora do repositório: guarde uma cópia em lugar seguro.
if [ ! -f chave/zum.jks ]; then
  mkdir -p chave; openssl rand -hex 24 > chave/senha.txt
  keytool -genkeypair -keystore chave/zum.jks -storepass:file chave/senha.txt -alias zum -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Zum, O=Lumen Connection" 2>/dev/null
fi
java -jar "$BT/lib/apksigner.jar" sign --ks chave/zum.jks --ks-pass file:chave/senha.txt --out ../Zum.apk obra/alinhado.apk
rm -f ../Zum.apk.idsig
java -jar "$BT/lib/apksigner.jar" verify --verbose ../Zum.apk | head -4
