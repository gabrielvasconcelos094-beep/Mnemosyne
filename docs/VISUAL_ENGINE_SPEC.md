# Especificação do motor visual declarativo

O Mnemosyne desenha diagramas e gráficos a partir de **descrições em JSON** dentro do
pacote. O aplicativo interpreta cada descrição com componentes nativos do Jetpack
Compose (layouts e `Canvas`).

- Não há HTML, WebView, SVG completo, scripts nem fontes externas.
- O pacote só preenche parâmetros de componentes que o app já conhece.
- Implementação: `app/.../ui/visual/VisualRenderer.kt`.
- Modelo: `coursepackage/.../model/Visuals.kt`.
- Validação: `PackageValidator.visual`.

## Princípios

1. **Semântico antes de gráfico.**
   - A IA declara *o que* o visual representa (um fluxo, uma linha do tempo, uma
     comparação). O app decide *como* desenhar: espaçamento, tipografia, quebra de
     linha, tema claro ou escuro, tamanho de fonte do usuário.
   - O resultado é coerente entre cursos e se adapta a qualquer tela.
   - Coordenadas absolutas (`canvas`) são o último recurso.
2. **Tons, não cores.**
   - Os pacotes nomeiam **tons semânticos**; o tema do app define as cores de cada tom
     para o modo claro e o escuro.
   - Mudar a identidade visual do app (`ui/theme/Theme.kt`) muda todos os cursos, sem
     reimportar nada.
   - Isso também garante o contraste, porque um autor não pode escolher texto claro
     sobre fundo claro.
3. **Lista fechada.** Um `kind` ou `shape` desconhecido, um campo desconhecido ou um
   valor fora dos limites rejeita o pacote com uma mensagem que indica onde está o
   problema. Não há "tentar desenhar mesmo assim".
4. **Acessível.**
   - Todo visual exige `alt`.
   - Nos visuais compostos de texto (fluxo, linha do tempo, comparação, hierarquia,
     barras), o leitor de tela lê o `alt` e o texto dos elementos.
   - Nos visuais desenhados (ciclo, linhas, espectro), o app gera um resumo textual dos
     dados depois do `alt`.
   - O `canvas` expõe apenas o `alt`, que por isso deve ser completo.
5. **Visual só quando explica.** É regra de autoria, não do motor: veja
   [AUTHORING_GUIDE.md](AUTHORING_GUIDE.md#visuais).

## Uso no pacote

Um visual é sempre um bloco `visual`, dentro de `blocks` de um cartão de conteúdo ou do
`context` de uma pergunta:

```json
{
  "type": "visual",
  "alt": "O que o visual comunica, em uma ou duas frases.",
  "caption": "Legenda opcional, exibida abaixo (aceita **negrito** e *itálico*).",
  "visual": { "kind": "flow", "steps": [ ... ] }
}
```

## Tons

| Tom | Uso sugerido |
|---|---|
| `neutral` | Elementos de fundo, estados neutros |
| `accent` | Cor principal do app. Padrão para o elemento em foco |
| `sage` | Resultado positivo, crescimento, "funciona" |
| `clay` | Contraste, alerta, "não funciona", erro comum |
| `sky` | Informação, contexto |
| `ochre` | Destaque secundário, atenção |
| `plum` | Uma terceira categoria |

Cada tom tem duas cores no tema, uma **suave** (preenchimentos) e uma **forte** (texto,
contornos, linhas), em versões clara e escura.

Quando um elemento não declara tom, o padrão varia:

- `accent` em fluxo, linha do tempo, barras e na raiz da hierarquia;
- `neutral` no `canvas`;
- nas colunas de comparação, nas séries de linhas e nos marcadores do espectro, uma
  sequência automática (`accent`, `clay`, `sage`, `ochre`, `sky`, `plum`) que
  diferencia os itens.

**Não use cor como único portador de significado**: os rótulos devem bastar.

## Tipos (`kind`)

### `flow` — sequência de etapas

Etapas numeradas, de cima para baixo, ligadas por setas. Serve para processos,
procedimentos e cadeias de causa e efeito.

```json
{ "kind": "flow", "steps": [
  { "label": "Estudar", "detail": "Primeira exposição" },
  { "label": "Tentar lembrar", "detail": "Sem olhar", "tone": "sage" },
  { "label": "Conferir", "detail": "Feedback e correção" } ] }
```

- `steps`: 2–12 itens. Cada um tem `label` (obrig., até 300 caracteres), `detail` (até
  600) e `tone`.

### `timeline` — eventos no tempo

Linha vertical com marcadores; a data aparece em destaque ao lado de cada evento.

```json
{ "kind": "timeline", "events": [
  { "date": "1885", "label": "Ebbinghaus publica a curva do esquecimento" },
  { "date": "2015", "label": "Replicação de Murre & Dros", "tone": "sky" } ] }
```

- `events`: 2–24 itens. Cada um tem `date` (texto livre, até 40 caracteres), `label`
  (obrig.), `detail` (até 600) e `tone`.
- A ordem é a do autor.

### `comparison` — tabela comparativa

Duas ou três colunas com cabeçalho colorido. Cada linha mostra seu rótulo em
maiúsculas pequenas numa faixa própria e, abaixo dele, os valores lado a lado, um por coluna.
Assim o rótulo não divide a largura com os valores na tela estreita.

```json
{ "kind": "comparison",
  "columns": [ { "title": "Reler" }, { "title": "Testar-se", "tone": "sage" } ],
  "rows": [ { "label": "Sensação ao estudar", "values": ["Fluência", "Esforço"] } ] }
```

- `columns`: 2–3 itens, cada um com `title` (até 80 caracteres) e `tone`.
- `rows`: 1–12 itens, cada um com `label` (até 120) e `values` (até 400 cada).
- Cada linha deve ter **exatamente um valor por coluna**.

### `hierarchy` — árvore

Nós aninhados com recuo, para taxonomias, classificações e partes de um todo.

```json
{ "kind": "hierarchy", "root": { "label": "Memória", "children": [
  { "label": "Declarativa", "children": [ { "label": "Episódica" }, { "label": "Semântica" } ] },
  { "label": "Não declarativa" } ] } }
```

- Cada nó tem `label` (até 120 caracteres), `detail` (até 400), `tone` e `children`.
- No máximo 5 níveis e 60 nós.

### `cycle` — processo circular

Etapas dispostas em círculo, ligadas por arcos com setas, com texto central opcional e
uma legenda numerada abaixo.

```json
{ "kind": "cycle", "center": "Ciclo de estudo",
  "steps": [ { "label": "Planejar" }, { "label": "Praticar" }, { "label": "Avaliar" } ] }
```

- `steps`: 3–8 itens, cada um com `label` (até 60 caracteres) e `detail` (até 400).
- `center`: até 60 caracteres.
- Os tons são automáticos.

### `bar_chart` — quantidades por categoria

Barras horizontais, com rótulo e valor escrito ao lado.

- Por padrão, todas as barras têm **a mesma cor**: é uma única grandeza, e cores
  diferentes sugeririam categorias diferentes.
- Use `tone` numa barra apenas para **destacá-la**.

```json
{ "kind": "bar_chart", "unit": "dias",
  "bars": [ { "label": "1ª revisão", "value": 2 }, { "label": "2ª revisão", "value": 5 } ] }
```

- `bars`: 1–12 itens, cada um com `label` (até 80 caracteres), `value` (finito, ≥ 0) e
  `tone`.
- `unit`: até 60 caracteres.
- `max`: o topo da escala; o padrão é o maior valor. Precisa ser ≥ a todos os valores.

### `line_chart` — séries ao longo de um eixo numérico

Até 4 séries com legenda, eixos com rótulos e valores mínimo e máximo.

```json
{ "kind": "line_chart", "xLabel": "Dias", "yLabel": "Retido (%)", "yMin": 0, "yMax": 100,
  "series": [ { "label": "Ilustrativo", "points": [ {"x": 0, "y": 100}, {"x": 1, "y": 45}, {"x": 6, "y": 25} ] } ] }
```

- `series`: 1–4 itens, cada um com `label` (até 80 caracteres), `points` (2–200, `x`
  em ordem crescente, valores finitos) e `tone`.
- `xLabel`/`yLabel`: opcionais.
- `yMin`/`yMax`: opcionais; `yMin` < `yMax`. Pontos fora do intervalo geram aviso e
  são cortados.
- **Dados ilustrativos devem ser declarados como tal** no rótulo ou na legenda. O
  curso de exemplo faz isso.

### `spectrum` — posições num contínuo

Uma régua entre dois extremos, com marcadores. Serve para graus ("mais superficial ↔
mais profundo") ou posições teóricas.

```json
{ "kind": "spectrum", "from": "Reconhecer", "to": "Transferir",
  "markers": [ { "label": "Escolher a definição", "position": 0.15 },
               { "label": "Aplicar em caso novo", "position": 0.9, "tone": "sage" } ] }
```

- `from`/`to`: obrig., até 60 caracteres.
- `markers`: 1–10 itens, cada um com `label` (até 80), `position` (0 a 1), `detail` e
  `tone`.
- Rótulos próximos são empilhados automaticamente para não se sobreporem.

### `icons` — pictogramas (formato 1.1)

```json
{ "kind": "icons", "connector": "plus", "items": [
  { "icon": "sun", "label": "Luz", "tone": "ochre" },
  { "icon": "water", "label": "Água", "tone": "sky" } ] }
```

- `items`: 1–8 × { `icon` (obrig.), `label`?, `detail`?, `tone`? }.
- `connector`: `none` (padrão), `plus`, `arrow`, `equals` ou `versus`. Com conector,
  são 2–4 itens numa linha (relação "A + B → C"); sem conector, 1 item vira um emblema
  grande e vários itens formam uma grade.
- Um ícone desconhecido aparece como "?" e gera aviso na importação.

### Ícones embutidos

- 104 pictogramas com nomes curtos em inglês (`brain`, `book`, `idea`, `globe`...). A
  lista completa está em `IconLibrary` (módulo `:coursepackage`), no esquema JSON
  (`$defs.iconName`) e no prompt de autoria.
- Os desenhos são os Material Symbols do Google (contorno, grade de 24 px), licença
  Apache 2.0 ([licenses/material-symbols-LICENSE.txt](../licenses/material-symbols-LICENSE.txt)).
  Eles são **parte do app**, não do pacote: o pacote só escolhe um nome, e nada do
  pacote é desenhado como caminho vetorial além do que o `canvas` já permitia.
- O campo `icon` existe em `flow` (substitui o número da etapa), `cycle`, `timeline`,
  `comparison` (colunas) e `hierarchy`. No `canvas`, a forma `icon` aceita `name`, `x`,
  `y` (canto superior esquerdo), `size` (padrão 48) e `tone`.
- Para leitores de tela, os ícones são decorativos: o significado está no rótulo e no
  `alt`.

### `canvas` — ilustração vetorial restrita

Um sistema de coordenadas próprio (`width` × `height`, de 10 a 4.000), escalado para
caber na largura da tela, com a proporção limitada entre 0,4 e 4. Use-o **só** quando
nenhum tipo semântico serve: esquemas espaciais, figuras geométricas, anotações sobre
formas.

```json
{ "kind": "canvas", "width": 320, "height": 160, "elements": [
  { "shape": "rect", "x": 10, "y": 40, "width": 120, "height": 70, "radius": 10, "tone": "sky" },
  { "shape": "line", "x1": 130, "y1": 75, "x2": 190, "y2": 75, "arrow": "end" },
  { "shape": "circle", "cx": 250, "cy": 75, "r": 40, "tone": "sage", "filled": false },
  { "shape": "path", "d": "M 20 150 Q 160 110 300 150", "tone": "clay" },
  { "shape": "text", "x": 70, "y": 80, "text": "Entrada", "align": "center", "bold": true } ] }
```

- Até 300 elementos.
- Coordenadas finitas com |valor| ≤ 100.000; dimensões e raios não negativos.

| `shape` | Campos |
|---|---|
| `rect` | `x`, `y`, `width`, `height`, `radius` (0), `tone`, `filled` (true) |
| `circle` | `cx`, `cy`, `r` (> 0), `tone`, `filled` (true) |
| `line` | `x1`, `y1`, `x2`, `y2`, `tone`, `arrow`: `none`/`end`/`start`/`both`, `dashed` |
| `path` | `d` (sintaxe do atributo `d` do SVG, até 8.000 caracteres), `tone`, `filled` (false) |
| `text` | `x`, `y` (linha de base, como no SVG), `text` (até 200), `size`: `small`/`medium`/`large`, `align`: `start`/`center`/`end`, `bold`, `tone` |

**O que existe de "SVG"**: apenas os dados de caminho (`d`).

- São aceitos os comandos `M L H V C S Q T A Z` (maiúsculos e minúsculos), números,
  espaços e vírgulas.
- O `PathData` do módulo `:coursepackage` analisa o texto e rejeita qualquer outro
  caractere, comando sem argumentos completos, número não finito ou caminho que não
  comece com `M`.
- Só então o texto é convertido em `Path` do Compose.
- Não existem elementos SVG, estilos, transformações, gradientes, filtros, referências
  externas nem texto em caminho.

O texto do `canvas` não pode ficar menor que 9 dp na tela.

## Imagens

Para fotografias, reproduções de obras, mapas complexos e figuras de artigos, use o
bloco `image` (PNG, JPEG ou WebP no pacote, com `alt` e, de preferência, `credit`).

- O app verifica o tipo real e as dimensões antes de decodificar.
- O app decodifica com subamostragem para a largura da tela.
- Os direitos de uso das imagens são responsabilidade de quem produz o pacote.

## Por que não SVG completo

A proposta inicial admitia "elementos vetoriais SVG". O SVG completo foi **rejeitado**
([ADR-0006](ADR/0006-visuais-semanticos-e-tons.md)):

- Ele inclui scripts, referências externas, entidades XML (ataques de expansão),
  `foreignObject` e CSS. Sanitizar tudo isso com segurança é um projeto à parte.
- O Android não tem um renderizador de SVG geral nativo; seria preciso uma biblioteca
  de terceiros ou uma WebView, que reabriria a porta para HTML e JavaScript.
- IAs produzem SVG com coordenadas frágeis: texto que transborda, sobreposições e
  cores fixas que somem no tema escuro. Os tipos semânticos eliminam essa classe de
  erro.

O que o SVG tinha de útil, as formas vetoriais livres, está no `path` do `canvas`, com
um analisador próprio e restrito.

## Limitações atuais

- Não há mapa conceitual com grafo livre, porque o layout automático de grafos é
  difícil de fazer bem em tela de celular. Para relações, use `hierarchy`,
  `comparison` ou `canvas`.
- Os gráficos não são interativos: sem toque para ver valores e sem zoom.
- Os visuais não têm animação de entrada.
- O tipo `cycle` está implementado e validado, mas não aparece no curso de
  demonstração nem nos testes com captura de tela.
