# Guia de autoria — produzir cursos para o Mnemosyne com uma IA

Este guia serve a quem vai pedir um curso a uma IA (Claude, ChatGPT ou outra) e à
própria IA. Ele pode ser anexado inteiro à conversa.

## Pelo próprio aplicativo (o caminho mais simples)

No app, toque em **Criar um curso com IA** (tela inicial, botão "Adicionar curso" da
biblioteca ou Ajustes → Cursos):

1. Descreva o curso (assunto ou material, público, observações) e escolha:
   - **idioma** (português do Brasil por padrão; inglês britânico ou americano, francês,
     espanhol, alemão, italiano) e, fora do português, o seu nível nesse idioma;
   - **explicação**: acessível (padrão), equilibrada ou técnica. Muda o jeito de
     escrever, não o conteúdo;
   - **tamanho dos cartões**: curtos (padrão; uma ideia por tela, 1 a 3 frases), médios
     ou longos;
   - **profundidade** e **tamanho do curso**;
   - **ilustrações**: só os visuais do app, ou também imagens em arquivo, para IAs que
     executam código (por exemplo, gráficos e esquemas desenhados com Python) e entregam
     um `.mnemosyne` em ZIP.
2. **Copiar prompt** ou **Enviar para um app** (ChatGPT, Claude, Gemini…). O prompt é
   autossuficiente: traz o formato completo, as regras pedagógicas e de honestidade e um
   exemplo válido. Basta anexar o seu material na conversa.
3. Quando a IA responder, copie o bloco de código e toque em **Importar o texto
   copiado** (o app ignora o texto em volta do JSON), ou baixe o arquivo e use
   **Importar arquivo**.
4. Se o curso for recusado, **Copiar os erros para a IA** gera uma mensagem com cada
   problema e o pedido de correção; cole na mesma conversa.

O texto do prompt fica em `app/src/main/assets/authoring/prompt.txt`. Um teste garante
que ele cita todos os tipos do formato e que o exemplo embutido é um pacote válido.

O restante deste guia é a versão completa, útil no computador ou para revisar cursos.

## Fluxo de trabalho no computador

1. **Anexe à conversa**:
   - este guia;
   - [COURSE_PACKAGE_SPEC.md](COURSE_PACKAGE_SPEC.md) e
     [VISUAL_ENGINE_SPEC.md](VISUAL_ENGINE_SPEC.md);
   - o esquema [schema/mnemosyne-course-1.1.schema.json](schema/mnemosyne-course-1.1.schema.json);
   - o exemplo [examples/demo-course/course.json](../examples/demo-course/course.json);
   - o **material de origem** (livro, capítulo, artigo, apostila).
2. **Cole o prompt** da seção [Prompt modelo](#prompt-modelo) e complete os campos
   entre colchetes.
3. **Peça primeiro o plano**: objetivos, módulos e aulas. Revise-o e só então peça o
   `course.json`. Em cursos grandes, peça um módulo por vez e junte os módulos no
   final (ver [Cursos longos](#cursos-longos)).
4. **Valide** no computador:

   ```bash
   python3 tools/validate_package.py course.json
   ```

   Devolva à IA os erros, que trazem o local exato, e peça a correção.
5. **Importe** no aplicativo:
   - **sem imagens**: importe o `course.json` diretamente;
   - **com imagens**: crie uma pasta com `course.json` e `assets/`, compacte-a em ZIP e
     renomeie para `.mnemosyne`.
   - Leia os avisos pedagógicos do diálogo de importação: eles apontam fragilidades
     comuns.
6. **Revise o conteúdo**. O aplicativo não verifica se o conteúdo está certo. Confira
   ao menos:
   - as referências (elas existem? dizem o que o curso afirma?);
   - as respostas corretas das perguntas;
   - os números.

## Regras para a IA

### Formato

- Produza **um único objeto JSON** válido, sem comentários, sem texto antes ou depois e
  sem vírgulas finais.
- Use **apenas** os campos e tipos da especificação: campos desconhecidos fazem o
  pacote ser recusado.
- Use `"format": "mnemosyne-course"` e `"formatVersion": "1.1"`.
- O `id` do curso deve ser minúsculo e estável, como `historia.revolucao-francesa`.
  Os ids de aulas, cartões e flashcards devem ser curtos e significativos (`l3`,
  `l3-c4`, `l3-q2`, `f12`) e únicos no curso.
- Texto: apenas `**negrito**` e `*itálico*`. Sem HTML, Markdown de títulos, links ou
  LaTeX. Escreva fórmulas em texto, como "E = m·c²".
- Escreva no idioma de `language`, com ortografia cuidadosa.

### Estrutura pedagógica

- **Comece pelos objetivos.**
  - Escreva de 3 a 7 objetivos **observáveis** ("explicar por que…", "distinguir X de
    Y", "aplicar… a um caso novo"), e não "conhecer" ou "entender".
  - Cada objetivo deve ser exercitado por pelo menos uma pergunta.
- **A estrutura segue o conteúdo**, não um molde.
  - Um curso de vocabulário pode ter aulas curtas com muitas perguntas de recuperação.
  - Um curso de filosofia pode ter cartões longos de exposição, citações comentadas e
    autoexplicação.
  - Não repita a mesma sequência (introdução → conceito → exemplo → pergunta) em todas
    as aulas.
- **Aulas de 5 a 15 minutos**, em geral de 5 a 15 cartões. Uma aula tem uma ideia
  central.
- **Intercale prática com exposição.**
  - Depois de 2 a 4 cartões de conteúdo, coloque uma pergunta ou autoexplicação sobre o
    que acabou de ser apresentado. Em aulas longas, inclua também uma pergunta que
    retome uma aula anterior.
  - Termine aulas substanciais com uma síntese (`role: "synthesis"`).
- **Cartões podem ser longos** quando o assunto exige: eles rolam. Prefira, porém,
  dividir quando houver duas ideias.

### Profundidade

Declare em `depth` e respeite a escolha.

| `depth` | O que caracteriza | O que **não** a caracteriza |
|---|---|---|
| `essential` | Ideias centrais, vocabulário básico, exemplos claros; poucas ressalvas | Simplificações erradas: simplificar não é distorcer |
| `intermediate` | Relações entre conceitos, mecanismos, aplicações, contraexemplos, erros comuns | Apenas "mais cartões" |
| `advanced` | Desenvolvimento teórico, contexto histórico e intelectual, debates, limites das evidências, posições divergentes, leitura de trechos da fonte | Jargão sem explicação |

A profundidade não é medida pelo número de cartões. Um curso aprofundado preserva as
nuances do original: não transforme uma tese discutível em fato nem resuma um argumento
apagando suas premissas.

### Perguntas

- **Toda pergunta tem `explanation`.** A explicação diz por que a resposta correta é
  correta, e não apenas "a resposta é B".
- **Use `feedback` nas opções erradas** para nomear o equívoco que cada uma
  representa. As opções erradas devem ser **plausíveis**, baseadas em erros reais, e
  não absurdas.
- **Varie a posição da opção correta.** O app mostra as opções na ordem do JSON.
- **Declare o `purpose`** com honestidade:
  - `recall`: lembrar um fato, termo ou definição;
  - `understanding`: explicar, relacionar, distinguir;
  - `application`: usar a ideia num caso parecido com os do curso;
  - `transfer`: usar a ideia num caso **diferente**, em outro domínio ou com outra
    aparência superficial. Inclua ao menos uma questão de transferência por módulo.
    Reconhecer uma definição não é dominar um conceito.
- **Prefira produzir a reconhecer.** Use `free_recall` com `modelAnswer` e `criteria`
  (de 2 a 4 critérios verificáveis, como "menciona que…") para as ideias mais
  importantes. O estudante se autoavalia a partir dos critérios.
- `true_false` serve para afirmações com uma armadilha conceitual real. Use com
  moderação.
- `ordering` serve para sequências com lógica (etapas, cronologia, causa e efeito).
  Escreva os itens **na ordem correta**.
- `multiple_choice` deve ter de 2 a 4 corretas entre 4 a 6 opções, e o enunciado deve
  deixar claro que há mais de uma.
- Use `reviewCardId` para apontar o cartão que explica o assunto da pergunta.
- Use `concepts` com rótulos consistentes (sempre o mesmo texto para o mesmo conceito).
  Eles agrupam as dificuldades nas estatísticas do estudante.
- Em cursos de resolução de problemas, **intercale** tipos de problema nas perguntas
  de revisão do módulo, para que o estudante precise reconhecer qual ideia aplicar.

### Autoexplicação (`reflection`)

- Peça explicações de **por quê** e **como** ("Explique por que…", "O que mudaria
  se…"), e não resumos.
- Forneça `modelAnswer` (uma explicação possível, não "a" resposta) e `criteria`.
- Use uma ou duas por aula, nos pontos conceitualmente mais densos.

### Flashcards

- São **independentes** dos cartões: um flashcard é **uma pergunta precisa com uma
  resposta curta** (idealmente uma frase; mais de 600 caracteres gera aviso).
- Um fato por flashcard. Evite listas longas no verso.
- A frente deve ser respondível sem ambiguidade. Use `explanation` para contexto ou
  exemplo.
- Ligue cada flashcard à aula que o ensina (`lessonId`). Ele só entra na revisão
  depois que o estudante concluir essa aula.
- Quantidade orientativa: de 2 a 6 por aula, para o que vale a pena lembrar daqui a
  meses. Não transforme cada frase em flashcard.

### Visuais

- **Só use um visual se ele explicar algo que o texto sozinho explica pior**: uma
  sequência, uma estrutura, uma comparação, uma tendência, uma relação espacial.
  Nunca inclua visual decorativo. Num curso de cartões curtos, isso costuma dar um
  visual a cada 2 ou 3 cartões de conteúdo.
- **Escolha pelo significado**:
  - processo → `flow`;
  - cronologia → `timeline`;
  - contraste de 2 ou 3 coisas → `comparison`;
  - classificação → `hierarchy`;
  - processo circular → `cycle`;
  - quantidades → `bar_chart`;
  - evolução numérica → `line_chart`;
  - graus entre dois polos → `spectrum`;
  - conceito-chave, pequeno conjunto ou relação simples (A + B → C) → `icons`.
  - `canvas` só quando nada disso serve.
- **Pictogramas**: o campo `icon` (em `flow`, `cycle`, `timeline`, `comparison` e
  `hierarchy`) e o visual `icons` usam os 104 ícones embutidos no app. Use só nomes da
  lista ([VISUAL_ENGINE_SPEC.md](VISUAL_ENGINE_SPEC.md#ícones-embutidos)).
- **Texto e visual juntos**: coloque o visual no mesmo cartão do texto que o explica,
  com uma legenda que diga o que observar.
- **`alt` obrigatório**: escreva o que o visual **comunica**, e não "diagrama de
  fluxo".
- **Números**:
  - nunca invente dados apresentados como reais;
  - dados ilustrativos devem ser identificados como tais no rótulo ou na legenda;
  - dados reais devem citar a fonte (`sourceIds` no cartão).
- Não use cores: use **tons** (`accent`, `sage`, `clay`, `sky`, `ochre`, `plum`,
  `neutral`) e só quando o tom significa algo.
- No `canvas`, mantenha os textos curtos e deixe margens. O app escala a figura para a
  largura da tela, então textos pequenos ficam ilegíveis.

### Referências

- **Nunca invente referências.**
  - Cite apenas obras que você sabe que existem, com os dados que você sabe que estão
    corretos.
  - Na dúvida sobre DOI, ano ou página, **omita o campo**: uma referência incompleta é
    melhor que uma falsa.
  - Se o curso se baseia só no material fornecido, cite esse material.
- Use `citation` completa (APA ou similar) e `note` para dizer o que a fonte sustenta
  no curso ou para registrar ressalvas ("estudo com um único participante",
  "posição contestada por…").
- Ligue os cartões às fontes (`sourceIds`), sobretudo os que trazem dados, citações ou
  afirmações discutíveis.
- Distinga no texto: **consenso**, **evidência forte**, **evidência preliminar**,
  **hipótese** e **opinião do autor da obra**.
- Citações literais (`quote`) devem ser fiéis e atribuídas (`attribution` ou
  `sourceId`). Se a tradução for sua, diga isso na atribuição.
- Registre em `producedWith` como o curso foi produzido, por exemplo: "Gerado por
  Claude a partir do livro X (edição Y), capítulos 1–4; não revisado por especialista."

### Imagens

- Inclua imagens apenas quando o usuário as fornecer, quando ele tiver direito de
  usá-las ou quando você as desenhar com código. Uma IA sem execução de código
  normalmente **não** pode entregar arquivos binários:
  - use visuais declarativos;
  - ou deixe instruções para o usuário adicionar a imagem em `assets/`.
- IAs que executam código podem desenhar figuras (matplotlib, Pillow) e entregar um ZIP
  `curso.mnemosyne` com `course.json` na raiz e as imagens em `assets/`. Imagens de
  geradores de imagem servem só como ilustração sem texto e sem detalhes factuais, com
  `credit` indicando que foram geradas por IA.
- Formatos: PNG, JPEG ou WebP, até 8.192 px por lado e 20 MB. Caminho
  `assets/nome-simples.png`, sem espaços nem acentos.

### Atualizar um curso existente

- Mantenha o mesmo `id` do curso e aumente `version` (por exemplo `1.0.0` → `1.1.0`).
- **Preserve os ids** de aulas, cartões e flashcards que continuam existindo. É por
  eles que o histórico do estudante se mantém.
- Dê ids novos a itens novos e não reaproveite o id de um item removido.

## Cursos longos

Um livro inteiro raramente cabe numa única resposta de uma IA.

1. Peça o **plano completo** (metadados, objetivos, módulos, aulas com objetivos e
   `sources`).
2. Peça **um módulo por vez**, como um objeto `Module` JSON, com os flashcards
   daquele módulo à parte.
3. Junte tudo num `course.json` (à mão ou pedindo à IA que monte o arquivo final a
   partir das partes), e valide.

Mantenha os ids com prefixo de módulo (`m2-l3-c4`) para evitar colisões entre partes.

## Prompt modelo

```text
Você vai produzir um curso para o aplicativo Mnemosyne, no formato
Mnemosyne Course Package 1.1. Anexei:
- AUTHORING_GUIDE.md (regras de autoria — siga-as),
- COURSE_PACKAGE_SPEC.md e VISUAL_ENGINE_SPEC.md (formato),
- mnemosyne-course-1.1.schema.json (esquema JSON),
- course.json do curso de demonstração (exemplo de formato e estilo),
- o material de origem: [título, autor, edição, capítulos/páginas a usar].

Curso desejado:
- Público: [quem vai estudar; o que já sabe]
- Objetivo do estudo: [para que a pessoa quer aprender isso]
- Profundidade (depth): [essential | intermediate | advanced]
- Tamanho aproximado: [número de módulos/aulas ou horas de estudo]
- Idioma: [pt-BR]
- Categoria: [literature | philosophy | linguistics | history | psychology |
  arts_film | sciences | languages | general]
- Ênfases ou exclusões: [...]

Etapa 1: responda apenas com o plano — objetivos observáveis, módulos, aulas (título,
objetivo, tipos de prática previstos) e as referências que você usará (somente obras
que você tem certeza de que existem; inclua o material fornecido). Aponte trechos do
material que são controversos ou que você não conseguiu interpretar com segurança.

Etapa 2 (após minha aprovação): produza o course.json completo, em um único bloco de
código JSON, sem nenhum texto fora dele. Antes de responder, confira:
1. todos os ids são únicos e todas as referências (sourceIds, reviewCardId, lessonId)
   existem;
2. cada single_choice tem exatamente uma opção correta, e a posição da correta varia;
3. toda pergunta tem explanation, e opções erradas têm feedback;
4. todo visual e imagem tem alt; nenhum visual é decorativo;
5. nenhum campo fora da especificação; nenhuma cor literal; nenhum HTML;
6. nenhuma referência, número ou citação inventados — o que é ilustrativo está
   identificado como ilustrativo.
```

## Problemas comuns

| Mensagem | Causa e correção |
|---|---|
| `Campo desconhecido "..."` | Erro de digitação ou campo inventado. Veja a grafia na especificação |
| `Tipo desconhecido "..."` | `type`/`kind`/`shape` fora da lista, como `"type": "matching"`. Use um tipo existente |
| `Escolha única precisa de exatamente uma opção correta` | Marque uma, e só uma, opção com `"correct": true` |
| `Referência bibliográfica inexistente` | O id em `sourceIds` não está em `sources` |
| `A imagem "..." não está no pacote` | Faltou o arquivo em `assets/`, ou foi importado um `course.json` solto com imagens |
| `Texto alternativo obrigatório` | Preencha `alt` |
| `course.json não é um JSON válido` | Vírgula sobrando, aspas tipográficas (“ ”) no lugar de aspas retas, texto fora do JSON |
| Aviso `pedagogy.no_retrieval` | A aula tem 4 ou mais cartões e nenhuma prática. Acrescente uma pergunta ou autoexplicação |

## Limitações do sistema que o autor deve conhecer

- Não há correção automática de texto livre: `free_recall` e `reflection` dependem da
  autoavaliação.
- Não há exercícios de associação (ligar colunas), lacunas, áudio, vídeo ou fórmulas
  matemáticas formatadas.
- Não há links clicáveis: URLs nas referências são exibidas como texto.
- As opções são exibidas na ordem do JSON; só os itens de `ordering` são embaralhados.
- O curso não pode definir cores, fontes ou layout livre. A aparência é do aplicativo.
