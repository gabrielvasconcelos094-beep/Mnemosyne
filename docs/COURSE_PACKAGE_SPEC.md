# Especificação do formato de pacote — Mnemosyne Course Package 1.1

- **Identificador do formato**: `mnemosyne-course`
- **Versão do formato**: `1.1` (pacotes `1.0` continuam aceitos; ver [§9](#9-versionamento-do-formato-e-migrações))
- **Esquema formal**: [`schema/mnemosyne-course-1.1.schema.json`](schema/mnemosyne-course-1.1.schema.json)
  (JSON Schema, draft 2020-12)
- **Implementação de referência**: módulo `:coursepackage` (`PackageReader`,
  `PackageValidator`)
- **Exemplos**:
  - [`examples/minimal-course/course.json`](../examples/minimal-course/course.json), o
    menor curso útil;
  - [`examples/demo-course/`](../examples/demo-course/), o curso completo, com imagens e
    todos os tipos de cartão e de visual.

As palavras **deve**, **não deve** e **pode** são usadas no sentido normativo.

## 1. Arquivos aceitos

O aplicativo aceita duas formas. Ele decide pelo conteúdo do arquivo, não pela
extensão.

1. **`course.json` solto**: um único arquivo JSON em UTF-8 (BOM tolerado). É a forma
   mais fácil para uma IA de chat produzir. Não pode referenciar imagens.
2. **Pacote `.mnemosyne`**: um arquivo ZIP com:

   ```
   course.json          obrigatório, na raiz
   assets/              opcional: imagens png, jpg/jpeg ou webp, em qualquer subpasta
   ```

   - Um ZIP feito "compactando a pasta", com uma única pasta de topo que contém
     `course.json`, também é aceito.
   - Arquivos de lixo de compactadores (`__MACOSX/`, `.DS_Store`, `Thumbs.db`,
     `desktop.ini`) são ignorados em silêncio.
   - Outros arquivos são ignorados com um aviso.

### Por que um único `course.json`

A proposta inicial previa `manifest.json`, `course.json`, `sources.json`,
`flashcards.json` e `visuals/` separados. Ela foi **rejeitada**
([ADR-0003](ADR/0003-json-unico-com-zip-opcional.md)):

- Uma IA produz com muito mais confiabilidade **um** documento coerente do que vários
  arquivos que se referenciam por identificadores.
- Um único arquivo pode ser colado, enviado e validado de uma vez.
- O "manifesto" se resume a três campos (`format`, `formatVersion`, `id`) que cabem na
  raiz.
- Visuais declarativos ficam onde são usados, no cartão, e não num diretório à parte.

O ZIP continua existindo para transportar imagens.

## 2. Convenções gerais

- **Campos desconhecidos são erro.** A decodificação é estrita, para que erros de
  digitação (`"optinos"`) não passem despercebidos. A exceção é um pacote de versão
  menor mais nova (seção 9).
- **Tipos polimórficos** são identificados por um discriminador:
  - `type` em cartões e blocos;
  - `kind` em visuais;
  - `shape` em elementos de `canvas`.
  - Valor desconhecido é erro.
- **Identificadores** (`id` de módulos, aulas, cartões, opções, itens, flashcards e
  fontes):
  - até 80 caracteres entre `A–Z a–z 0–9 . _ -`, começando por letra ou dígito;
  - módulos, aulas, cartões, flashcards e fontes devem ser **únicos no curso inteiro**;
  - opções e itens devem ser únicos dentro da pergunta.
- **Identificador do curso** (`id` da raiz): 3 a 80 caracteres minúsculos, dígitos,
  `.`, `_` ou `-`. Por exemplo, `psicologia.memoria`. Ele identifica o curso para
  sempre (seção 8).
- **Texto**: há uma marcação inline mínima.
  - `**negrito**` e `*itálico*`; `\*` produz um asterisco literal.
  - Marcadores sem par ficam como texto literal.
  - **Nada mais é interpretado**: não há HTML, links, Markdown de blocos nem LaTeX.
  - Quebras de parágrafo se fazem com blocos `paragraph` separados.
- **Tamanhos de texto**:
  - títulos e rótulos curtos: até 300 caracteres;
  - textos longos (parágrafos, explicações, perguntas, respostas de referência):
    até 40.000 caracteres;
  - os rótulos de visuais têm limites menores (ver
    [VISUAL_ENGINE_SPEC.md](VISUAL_ENGINE_SPEC.md)).
  - Não há limite artificial de palavras por cartão: cartões longos rolam.

## 3. Raiz do documento

| Campo | Tipo | Obrig. | Descrição |
|---|---|---|---|
| `$schema` | string | não | URL ou caminho do esquema (ignorado) |
| `format` | `"mnemosyne-course"` | **sim** | |
| `formatVersion` | `"MAIOR.MENOR"` | **sim** | `"1.1"` nesta especificação (`"1.0"` também é aceito) |
| `id` | string | **sim** | Identificador estável do curso |
| `version` | string | não (`"1.0.0"`) | Versão do *conteúdo*, como `1.2.0`. Mostrada ao estudante e comparada na atualização |
| `language` | string | não (`"pt-BR"`) | Tag BCP 47 |
| `title` | string | **sim** | |
| `subtitle` | string | não | |
| `description` | string | **sim** | |
| `authors` | string[] | não | Autores do conteúdo ou da obra de origem |
| `producedWith` | string | não | Como o curso foi produzido. Por exemplo: "Claude, a partir do livro X, revisado por Y" |
| `discipline` | string | não | Por exemplo: "Psicologia cognitiva" |
| `category` | string | não | Uma das chaves `literature`, `philosophy`, `linguistics`, `history`, `psychology`, `arts_film`, `sciences`, `languages`, `general`, ou texto livre |
| `depth` | `essential` \| `intermediate` \| `advanced` | **sim** | Ver [AUTHORING_GUIDE.md](AUTHORING_GUIDE.md#profundidade) |
| `estimatedMinutes` | inteiro 1–100000 | não | |
| `objectives` | string[] | não (aviso se vazio) | Objetivos observáveis ("explicar…", "distinguir…") |
| `prerequisites` | string[] | não | |
| `tags` | string[] | não | |
| `cover` | objeto | não | `{ "tone": Tone, "image": "assets/capa.png" }`, ambos opcionais |
| `modules` | Module[] | **sim**, 1–100 | |
| `flashcards` | Flashcard[] | não (aviso se vazio), até 5.000 | |
| `sources` | Source[] | não, até 1.000 | |

**Tone** (tons semânticos, sem cores literais): `neutral`, `accent`, `sage`, `clay`,
`sky`, `ochre`, `plum`.

## 4. Módulos, aulas e cartões

**Module**:

| Campo | Tipo | Obrig. |
|---|---|---|
| `id` | id | **sim** |
| `title` | string | **sim** |
| `summary` | string | não |
| `lessons` | Lesson[] (1–100) | **sim** |

**Lesson**:

| Campo | Tipo | Obrig. |
|---|---|---|
| `id` | id | **sim** |
| `title` | string | **sim** |
| `summary` | string | não |
| `estimatedMinutes` | inteiro 1–1000 | não |
| `objectives` | string[] | não |
| `cards` | Card[] (1–300) | **sim** |

Todo cartão tem:

- `id` (obrigatório);
- `type` (obrigatório);
- `sourceIds` (ids de `sources`; referência inexistente é erro);
- `concepts` (rótulos livres que agrupam o desempenho nas estatísticas, como
  `"espaçamento"`).

### 4.1 `content` — cartão de exposição

| Campo | Tipo | Descrição |
|---|---|---|
| `role` | enum, opcional | `introduction`, `concept`, `context`, `theory`, `example`, `comparison`, `quote`, `illustration`, `application`, `synthesis`. Define o rótulo exibido e pequenos ajustes de layout |
| `title` | string, opcional | |
| `blocks` | Block[] | Conteúdo. O cartão precisa de título ou de ao menos um bloco |

### 4.2 Perguntas

Campos comuns a todas as perguntas:

| Campo | Tipo | Descrição |
|---|---|---|
| `prompt` | string, **obrig.** | Enunciado. Em `true_false`, é a afirmação a julgar |
| `purpose` | `recall` \| `understanding` \| `application` \| `transfer` | O que a pergunta verifica. O padrão varia por tipo (abaixo) |
| `context` | Block[] | Material exibido acima do enunciado: cenário, visual, citação |
| `explanation` | string | Explicação exibida após responder, qualquer que seja a resposta. Ausente gera aviso |
| `reviewCardId` | id de cartão | Cartão a rever quando a resposta não está correta. Id inexistente gera aviso e o link é ignorado |

| `type` | Campos próprios | `purpose` padrão | Regras |
|---|---|---|---|
| `single_choice` | `options`: Option[] | `recall` | 2–8 opções, **exatamente uma** `correct: true` |
| `multiple_choice` | `options`: Option[] | `understanding` | 2–8 opções, ao menos uma correta |
| `true_false` | `answer`: boolean | `recall` | |
| `ordering` | `items`: `{id, text}`[] | `understanding` | 2–10 itens, **escritos na ordem correta**. O app embaralha |
| `free_recall` | `modelAnswer` (obrig.), `criteria`: string[] | `recall` | Sem correção automática: o estudante compara e se autoavalia |

**Option**:

- `id` (obrig.) e `text` (obrig., até 2.000 caracteres);
- `correct` (padrão `false`);
- `feedback` (opcional): por que a opção está certa ou que equívoco ela representa.

### 4.3 `reflection` — autoexplicação

| Campo | Tipo | Descrição |
|---|---|---|
| `prompt` | string, **obrig.** | O que explicar |
| `hint` | string | Pista opcional, revelada sob demanda |
| `modelAnswer` | string | Uma explicação possível |
| `criteria` | string[] | O que uma boa explicação contempla |
| `context` | Block[] | |

O cartão não é corrigido nem conta na taxa de acerto. Sem `modelAnswer` e sem
`criteria`, o validador emite um aviso.

### 4.4 Blocos

| `type` | Campos | Observações |
|---|---|---|
| `heading` | `text` | Subtítulo dentro do cartão |
| `paragraph` | `text` | |
| `list` | `items`: string[] (1–50), `style`: `bullet` \| `number` | |
| `quote` | `text`, `attribution`?, `sourceId`? | Sem atribuição nem fonte, gera aviso |
| `definition` | `term`, `text` | |
| `callout` | `text`, `kind`: `note` \| `key` \| `example` \| `warning`, `title`? | `key` destaca a ideia central |
| `image` | `src`, `alt` (obrig.), `caption`?, `credit`? | `src` = `assets/...png\|jpg\|jpeg\|webp`, presente no ZIP |
| `visual` | `alt` (obrig.), `visual`: Visual, `caption`? | Ver [VISUAL_ENGINE_SPEC.md](VISUAL_ENGINE_SPEC.md) |

`alt` é obrigatório e não pode ser vazio. Ele deve dizer **o que a imagem comunica**,
e não apenas o que mostra.

## 5. Flashcards

| Campo | Tipo | Obrig. | Descrição |
|---|---|---|---|
| `id` | id | **sim** | Estável entre versões (seção 8) |
| `front` | string | **sim** | Uma pergunta específica |
| `back` | string | **sim** | Resposta concisa. Acima de 600 caracteres, gera aviso |
| `explanation` | string | não | Contexto ou exemplo mostrado com a resposta |
| `lessonId` | id de aula | não | Aula após a qual o flashcard entra na revisão. Sem ele, o flashcard entra quando qualquer aula do curso for concluída |
| `sourceIds` | id[] | não | |
| `tags` | string[] | não | |

Flashcards são independentes dos cartões de aula: um cartão pode ser longo, mas um
flashcard deve ser curto.

## 6. Referências (`sources`)

| Campo | Tipo | Obrig. | Descrição |
|---|---|---|---|
| `id` | id | **sim** | |
| `citation` | string | **sim** | Referência completa formatada (APA ou similar) |
| `type` | `book` \| `chapter` \| `article` \| `review` \| `website` \| `other` | não | |
| `year` | inteiro −3000–2100 | não | |
| `doi` | string | não | Sem o prefixo `https://doi.org/` |
| `url` | string | não | Deve começar por `http://` ou `https://`. **O app apenas exibe o endereço**, sem abri-lo |
| `note` | string | não | O que a fonte sustenta no curso, ou ressalvas sobre ela |

Uma fonte declarada e nunca citada (`sourceIds` de cartões e flashcards, ou `sourceId`
de citações) gera um aviso.

## 7. Validação

A validação acontece em camadas. A primeira falha bloqueante interrompe a importação,
e **nada** é gravado.

1. **Arquivo**: tamanho, tipo (ZIP ou JSON pelos bytes iniciais), integridade do ZIP,
   caminhos, duplicatas e limites (ver [SECURITY.md](SECURITY.md)).
2. **Imagens**: a extensão permitida deve corresponder ao conteúdo real, e as
   dimensões devem respeitar os limites.
3. **JSON**: profundidade máxima de 64 níveis, sintaxe, objeto na raiz.
4. **Versão**: `formatVersion` presente e no formato MAIOR.MENOR; migração (seção 9).
5. **Estrutura**: decodificação estrita. Campo obrigatório ausente, campo desconhecido,
   tipo errado ou valor fora da enumeração são erros.
6. **Semântica**:
   - ids e unicidade;
   - referências a fontes, aulas e imagens;
   - coerência das perguntas (número de opções e de corretas, ids de itens);
   - limites de visuais;
   - texto alternativo e tamanhos de texto.
7. **Avisos pedagógicos**, que não bloqueiam:
   - curso sem objetivos ou sem flashcards;
   - aula com 4 ou mais cartões sem nenhuma prática;
   - aula só com perguntas;
   - pergunta sem explicação;
   - autoexplicação sem referência;
   - citação sem atribuição;
   - flashcard longo;
   - fonte não citada.

Cada problema é relatado com:

- **código** estável, como `question.single_correct`;
- **local** em notação JSONPath, como `$.modules[0].lessons[2].cards[5].options`;
- **mensagem em português** que explica o que corrigir.

O estudante vê os erros e avisos no diálogo de importação.

**Validar a estrutura não valida o conteúdo.** Um pacote perfeitamente válido pode
conter afirmações falsas, referências inventadas ou explicações ruins. O app diz isso
na página de cada curso.

### Validação fora do aparelho

```bash
pip install jsonschema           # opcional; sem ele, só as verificações de referências
python3 tools/validate_package.py curso.mnemosyne   # ou course.json
```

O script aplica o JSON Schema e repete as principais verificações semânticas
(unicidade, referências, opção correta única, imagens presentes). Ele retorna 0 se o
pacote é válido, 1 se há erros e 2 se não foi possível ler o arquivo.

O aplicativo continua sendo a autoridade: só ele aplica os limites de descompressão,
inspeciona os cabeçalhos das imagens e analisa os dados de `path`.

## 8. Atualização de cursos

Importar um pacote cujo `id` já existe **atualiza** o curso:

- O conteúdo (curso, módulos, aulas, cartões, flashcards importados e imagens) é
  substituído por inteiro.
- **Os dados do estudante são preservados**:
  - progresso e posição;
  - respostas e autoexplicações;
  - marcadores;
  - favorito e categoria;
  - estado de revisão e histórico dos flashcards.
- Esses dados se ligam ao conteúdo **pelos identificadores**. Por isso, numa nova
  versão:
  - **mantenha** os ids de aulas, cartões e flashcards que continuam existindo, mesmo
    que o texto mude;
  - **use ids novos** para itens realmente novos;
  - **não reutilize** o id de um item removido para outro item diferente.
- Flashcards importados ausentes na nova versão são removidos, com o seu estado de
  revisão.
- Flashcards novos cuja aula já foi concluída entram na revisão imediatamente.
- Se `version` for menor que a instalada (comparação numérica por partes, como
  `1.10.0` > `1.9.2`), a importação acontece, mas com o aviso `course.version_older`.
  Não há bloqueio: voltar a uma versão anterior pode ser intencional.

## 9. Versionamento do formato e migrações

O formato segue **MAIOR.MENOR**.

- **Mudança menor** (1.0 → 1.1): só acrescenta campos ou tipos **opcionais**. Um
  aplicativo 1.0 que recebe um pacote 1.1:
  - lê o pacote em modo tolerante, ignorando campos desconhecidos;
  - avisa o estudante (`format.newer_minor`).
  - **Atenção**: um *tipo* novo de cartão ou visual continua sendo erro nesse caso,
    porque o app não saberia exibi-lo. Versões menores devem, portanto, evitar exigir
    tipos novos.
- **Mudança maior** (1.x → 2.0): pode remover ou renomear campos.
  - Um aplicativo que só conhece 1.x recusa pacotes 2.x (`format.version.newer`) com o
    pedido de atualizar o app.
  - Um aplicativo 2.x lê pacotes 1.x aplicando **migrações** registradas
    (`PackageMigration`).
  - As migrações transformam a árvore JSON antes da decodificação, passo a passo
    (1.x → 2.0 → 2.1...), e cada passo precisa atualizar `formatVersion`.
- O pacote original é guardado como foi importado. A migração acontece a cada leitura,
  de modo que um backup antigo continua restaurável.

O registro de migrações está vazio: a 1.1 só acrescenta itens opcionais, então um
pacote 1.0 é lido como está. O mecanismo é testado com uma migração fictícia.

### Mudanças da 1.1

Todas opcionais:

- novo visual `icons` (pictogramas com rótulos, com `connector` opcional);
- campo `icon` em etapas de `flow` e `cycle`, eventos de `timeline`, colunas de
  `comparison` e nós de `hierarchy`;
- nova forma `icon` no `canvas`.

Os ícones vêm de uma biblioteca embutida no app; o pacote só escolhe o nome. Um nome
desconhecido gera o aviso `visual.icon_unknown` e o visual é desenhado sem esse ícone.
Um app 1.0 recusaria o tipo `icons` (tipo novo), mas ignoraria o campo `icon`.

## 10. Limites

| Limite | Valor |
|---|---|
| Tamanho do arquivo importado | 200 MB |
| Entradas no ZIP | 2.000 |
| `course.json` | 12 MB |
| Cada imagem | 20 MB |
| Total descompactado | 300 MB |
| Taxa de compressão (entradas > 1 MB) | 100:1 |
| Profundidade do JSON | 64 |
| Dimensões da imagem | 8.192 px por lado, 40 milhões de pixels |
| Comprimento de caminho | 200 caracteres; segmentos `[A-Za-z0-9._-]{1,100}` |
| Módulos / aulas por módulo / cartões por aula | 100 / 100 / 300 |
| Flashcards / fontes | 5.000 / 1.000 |
| Opções / itens de ordenação | 2–8 / 2–10 |

## 11. Exemplo mínimo completo

Este arquivo é [`examples/minimal-course/course.json`](../examples/minimal-course/course.json).
Ele é importável como está, e um teste automatizado garante que continue válido e sem
avisos.

```json
{
  "format": "mnemosyne-course",
  "formatVersion": "1.1",
  "id": "exemplo.fotossintese",
  "version": "1.0.0",
  "language": "pt-BR",
  "title": "Fotossíntese em uma aula",
  "description": "Exemplo mínimo do formato: um módulo, uma aula, uma pergunta, um flashcard e uma referência.",
  "authors": ["Equipe Mnemosyne"],
  "producedWith": "Escrito à mão como exemplo do formato",
  "category": "sciences",
  "depth": "essential",
  "estimatedMinutes": 5,
  "objectives": ["Explicar de onde vem a massa de uma planta."],
  "modules": [{
    "id": "m1", "title": "O essencial",
    "lessons": [{
      "id": "l1", "title": "De onde vem a massa da árvore?",
      "cards": [
        {
          "id": "c1", "type": "content", "role": "concept", "title": "Carbono que vem do ar",
          "blocks": [
            { "type": "paragraph", "text": "Na fotossíntese, a planta usa a energia da luz para combinar **dióxido de carbono** do ar com água e formar açúcares." },
            { "type": "visual", "alt": "Fluxo: luz, CO2 e água entram; açúcar e oxigênio saem.",
              "visual": { "kind": "flow", "steps": [
                { "label": "Entradas", "detail": "Luz, CO₂ e água" },
                { "label": "Cloroplasto", "detail": "A energia da luz é armazenada em ligações químicas", "tone": "sage" },
                { "label": "Saídas", "detail": "Açúcar e oxigênio" } ] } }
          ],
          "sourceIds": ["campbell"], "concepts": ["fotossíntese"]
        },
        {
          "id": "q1", "type": "single_choice", "purpose": "understanding",
          "prompt": "A maior parte da massa seca de uma árvore vem principalmente…",
          "options": [
            { "id": "a", "text": "dos minerais do solo", "feedback": "Os minerais são essenciais, mas representam uma fração pequena da massa seca." },
            { "id": "b", "text": "do carbono do ar", "correct": true },
            { "id": "c", "text": "da água absorvida", "feedback": "A água fornece hidrogênio, mas a maior parte da massa seca é carbono fixado do CO₂." }
          ],
          "explanation": "O carbono do CO₂ atmosférico, fixado na fotossíntese, forma o esqueleto dos açúcares e da celulose.",
          "reviewCardId": "c1", "concepts": ["fotossíntese"]
        }
      ]
    }]
  }],
  "flashcards": [
    { "id": "f1", "front": "De onde vem a maior parte da massa seca de uma planta?",
      "back": "Do carbono do CO₂ do ar, fixado na fotossíntese.", "lessonId": "l1" }
  ],
  "sources": [
    { "id": "campbell", "type": "book", "year": 2020,
      "citation": "Urry, L. A., Cain, M. L., Wasserman, S. A., Minorsky, P. V., & Orr, R. B. (2020). Campbell Biology (12th ed.). Pearson." }
  ]
}
```

O curso de demonstração ([`examples/demo-course/course.json`](../examples/demo-course/course.json))
usa todos os tipos de cartão, oito dos nove tipos de visual (todos menos `cycle`), duas
imagens e oito referências.
