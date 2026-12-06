# ADR-0006 — Visuais semânticos e tons em vez de SVG e cores

- **Estado**: Aceito
- **Data**: 2026-12

## Contexto

A especificação pedia um motor visual declarativo em JSON, interpretado com componentes
nativos. Ele podia usar formas nativas, "elementos vetoriais SVG" e imagens, sem
execução de código. Pedia também que a identidade visual global pudesse mudar sem
refazer os cursos.

## Decisão

1. **Tipos semânticos primeiro**: `flow`, `timeline`, `comparison`, `hierarchy`,
   `cycle`, `bar_chart`, `line_chart` e `spectrum`. O pacote descreve o conteúdo
   (etapas, eventos, colunas, nós, valores); o app decide o layout e a tipografia.
2. **`canvas` restrito** como recurso de baixo nível: retângulos, círculos, linhas com
   setas, textos e **apenas os dados de caminho** (`d`) do SVG, analisados por um
   tokenizador próprio e estrito.
3. **Sem SVG completo**: nada de elementos, estilos, `<script>`, `<foreignObject>`,
   entidades, referências externas ou CSS.
4. **Tons semânticos em vez de cores**: os pacotes usam `accent`, `sage`, `clay`, `sky`,
   `ochre`, `plum` e `neutral`. O tema do app define as cores suave e forte de cada tom
   para o modo claro e o escuro.
5. **Lista fechada e validação estrita**: um `kind` ou `shape` desconhecido, ou um
   valor fora dos limites, rejeita o pacote.

## Alternativas consideradas

- **SVG completo** com sanitização ou biblioteca de renderização:
  - grande superfície de ataque (XML, entidades, scripts, recursos externos);
  - a única via nativa completa seria uma WebView, que reabriria a porta para
    HTML e JavaScript;
  - o SVG gerado por IA também costuma ter texto transbordando e cores fixas que
    quebram no tema escuro.
- **HTML/CSS em WebView**: rejeitado pela mesma razão de segurança e pela exigência
  explícita de não executar HTML ou JS.
- **Só imagens prontas**: perderia a adaptação ao tema e ao tamanho de fonte e
  pesaria nos pacotes. Também exigiria que a IA gerasse imagens, o que um chat
  normalmente não consegue entregar junto do JSON.
- **Cores literais nos pacotes** (`#RRGGBB`): impediriam mudar a identidade visual
  globalmente e permitiriam combinações ilegíveis, por exemplo no tema escuro.

## Consequências

- (+) A segurança é garantida por construção: não existe caminho do pacote até código
  executável.
- (+) Os visuais seguem o tema (claro e escuro), o tamanho de fonte do usuário e a
  largura da tela.
- (+) Para a IA, descrever "um fluxo de 4 etapas" é mais fácil e mais robusto do que
  posicionar coordenadas.
- (−) O repertório é limitado. Mapas conceituais livres, ilustrações ricas e gráficos
  de dispersão não existem. Novos tipos exigem uma versão nova do app e uma versão
  menor do formato.
- (−) As cores de cada tom precisam de cuidado de contraste nos dois temas. Esse ajuste
  foi feito por inspeção das capturas, não por medição automatizada.
