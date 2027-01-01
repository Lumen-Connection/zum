# Zum

<img src="docs/icone.png" width="112" alt="Ícone da Zum: um Z em retícula dentro de uma lupa">

Leitor de HQ, mangá e livro para Android, feito para ninguém precisar dar zoom. Um app Lumen Connection.

![A estante da Zum em seis temas](docs/temas.png)

## O que ele faz

- **Um quadro por vez.** A página é dividida em quadros e cada um ocupa a tela. Página de desenhos soltos aparece inteira, e em Ajustes você escolhe como ler cada página ou a edição toda: automático, página inteira ou por quadros. Quadros largos aparecem em partes, com a letra maior.
- **Balão ampliado.** Toque numa fala para ler em letra grande. Falas em inglês podem ser traduzidas para o português, sem internet. Espanhol, francês, italiano, alemão e japonês são pacotes que você baixa se quiser.
- **Tutorial que se aprende fazendo.** Na primeira vez, um quadrinho de exemplo ensina os gestos, um por um, e a escolher como ler uma página. Depois ele fica em Ajustes.
- **Livro com letra grande.** PDF e EPUB viram texto corrido, no tamanho que você escolher. O EPUB é dividido pelo sumário dele: atos e capítulos aparecem com o nome que têm.
- **Marcadores.** Marque a tela ou o quadro que está lendo e volte a ele depois.
- **Acha seus arquivos sozinho.** CBZ, CBR, PDF e EPUB do celular aparecem na estante. O que você está lendo já está lá quando o app abre, sem esperar a busca. PDF que não parece HQ, mangá nem livro fica à parte, em "Outros PDFs".
- **Busca na estante.** A lupa acha pelo título, autor, nome do arquivo ou pasta. Baixou algo agora? O botão de recarregar, ao lado de Ajustes, procura arquivos novos na hora.
- **Séries.** Volumes da mesma coleção ficam empilhados, e o fim de um leva ao próximo.
- **Diário.** O que você termina entra no diário sozinho, com data, nota e o que achou. Dá para ver por data ou por quadrinho, e registrar o que leu antes.
- **Nota por edição.** De meia em meia estrela. A nota do quadrinho é a média das edições que você avaliou.
- **Ranking e listas.** O ranking se monta pelas suas notas, por quadrinho ou por edição. As listas têm o nome, os quadrinhos e a ordem que você quiser.
- **Leitura sem interrupção.** Ao abrir uma HQ, os avisos ficam quietos. Dá para deixar passar só o essencial ou calar tudo, inclusive ligações. Ao fechar, tudo volta ao normal.
- **Doze temas em vidro.** O padrão usa as cores do que você está lendo.
- **Ícone do seu jeito.** São oito, em Ajustes. O novo aparece na tela inicial quando você sai do app.
- **Capas pela internet, se você quiser.** Nasce desligado.

![A escolha de ícone e o atalho trocado na tela inicial](docs/icones.png)

## Privacidade

Nenhum arquivo sai do celular. Não há conta nem rastreamento. Diário, notas e listas ficam só no aparelho: desinstalar o app apaga tudo.

- **Busca de capas:** só depois que você liga. Vai apenas o nome do arquivo, para Open Library, AniList e Wikipédia.
- **Versão nova:** uma vez por dia o app pergunta ao GitHub se saiu outra, sem enviar nada seu. Só baixa quando você toca em Atualizar, e dá para desligar em Ajustes.
- **Pacotes de idioma:** só quando você toca em Baixar. Vêm de huggingface.co e raw.githubusercontent.com, e nada do seu quadrinho é enviado.
- **Não perturbe:** usado nos modos "Só o essencial" e "Silêncio total".

## Desempenho

Estante, ajustes, quadrinhos e livros são nativos. As páginas são analisadas em Rust e desenhadas numa superfície própria da GPU. O navegador embutido do Android só é aberto para traduzir um balão e é fechado quando você sai da leitura.

No mesmo celular simulado, com páginas de 1988 × 3056 e 30 toques, um por segundo:

| | Imagens atrasadas | Travadas de 45 ms ou mais | Memória lendo |
|---|---|---|---|
| 0.8, só a página era nativa | 4% | 2 | cerca de 300 MB |
| 0.1.0 (antes 0.9), tudo nativo | 2% | 0 | de 80 a 110 MB |

Traduzir custa caro enquanto dura: de 680 a 900 MB a mais, devolvidos ao fechar a leitura. Falta medir em celulares de verdade.

## Gerar o APK

Precisa de Git Bash no Windows, JDK 17 e Android SDK com `build-tools 36.0.0` e `platform android-36`. Não usa Gradle.

```bash
ANDROID_HOME=D:/caminho/android-sdk bash android/gera.sh
```

Sai `Zum.apk` na raiz. Só a primeira vez precisa de internet, para baixar a biblioteca Transformers.js. Na primeira vez, o script cria a chave que assina o app em `android/chave/`, fora do repositório. Guarde uma cópia: sem ela, o celular recusa as próximas atualizações.

`android/motor.sh` testa e recompila o motor em Rust. Só precisa rodar se `motor/` mudar, e pede o Rust com os alvos de Android e o NDK.

`android/nativo.sh` recompila o leitor de CBR e só precisa rodar se `nativo/` ou `unrar/` mudar. Ele pede também o NDK.

## Pastas

| Pasta | O que tem |
|---|---|
| `android/motor/` | Motor em Rust: acha quadros, balões e texto em cada página e lê os capítulos de EPUB |
| `android/src/` | O app Android: estante, diário, ranking, listas, leitura, ajustes, arquivos, avisos e busca de capas |
| `leitor/` | A página invisível que traduz balões e a que traz os dados das versões até a 0.8 |
| `android/traducao/` | Modelos de leitura de texto e de tradução que rodam no celular |
| `android/unrar/`, `android/nativo/` | Leitura de CBR |

## Licença

[AGPL-3.0](LICENSE), com uma permissão adicional (seção 7): você pode combinar e distribuir este programa junto com o código do UnRAR, que tem licença própria.

O CBR é lido com o UnRAR, de Alexander Roshal ([licença](android/unrar/license.txt)). Esse código não pode ser usado para recriar o algoritmo de compressão RAR. As licenças da tradução e das letras estão em [licencas.txt](android/traducao/licencas.txt) e [licenca-lexend.txt](android/licenca-lexend.txt).
