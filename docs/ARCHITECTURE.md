# Arquitetura

Este documento descreve como o Mnemosyne 0.1.0 está organizado e por quê. As decisões
com alternativas relevantes estão registradas em [ADR/](ADR/).

## Visão geral

```
            ┌──────────────────────────── app (Android) ─────────────────────────────┐
 arquivo    │  UI (Compose)        ViewModels         Repositórios        Persistência│
 .mnemosyne │  telas, leitor,  →   estado da tela  →  Library/Study/   →  Room (SQLite)│
 ─────────► │  motor visual        (StateFlow /       Flashcard/Stats      DataStore   │
 (SAF)      │                       mutableState)     CourseImporter       arquivos    │
            │                                         BackupManager        privados    │
            └───────────────────────────────┬─────────────────────────────────────────┘
                                            │ usa
                              ┌─────────────▼──────────────┐
                              │ coursepackage (JVM puro)   │
                              │ modelo · leitura segura ·  │
                              │ validação · migrações      │
                              └────────────────────────────┘
```

São dois módulos Gradle:

| Módulo | Tipo | Responsabilidade |
|---|---|---|
| `:coursepackage` | biblioteca Kotlin/JVM, sem Android | Modelo do formato 1.x (kotlinx.serialization), leitura de ZIP/JSON não confiável, limites de recursos, validação semântica, avisos pedagógicos, migrações de versão, marcação inline e `path data` |
| `:app` | aplicativo Android | Banco de dados, importação para o armazenamento privado, interface, revisão espaçada, estatísticas, backup |

O formato ficou num módulo JVM separado por três motivos:

- tudo que trata entrada não confiável pode ser testado rapidamente na JVM, sem
  Android;
- a fronteira de segurança fica explícita;
- uma futura ferramenta de linha de comando ou de desktop pode reutilizar o mesmo
  código ([ADR-0001](ADR/0001-modulos-e-injecao-manual.md)).

Não se criaram mais módulos, por exemplo um por funcionalidade. Com o tamanho atual
eles só aumentariam o tempo de build e a configuração.

## Tecnologias

| Área | Escolha | Observação |
|---|---|---|
| Linguagem | Kotlin 2.5 | |
| Interface | Jetpack Compose (BOM 2026.12.00, Material 3) | Tema próprio. A fonte de leitura é Literata (OFL), embutida |
| Navegação | Navigation Compose 2.10 com rotas tipadas | |
| Banco | Room 2.8 (KSP) | Esquema exportado em `app/schemas/` |
| Preferências | DataStore Preferences | |
| JSON | kotlinx.serialization | Decodificação estrita: campo desconhecido é erro |
| Revisão espaçada | `io.github.open-spaced-repetition:fsrs:1.0.0` | Biblioteca oficial, licença MIT ([ADR-0005](ADR/0005-fsrs-via-java-fsrs.md)) |
| Testes | JUnit 4, Robolectric 4.18, Compose UI Test, Roborazzi | Testes de interface na JVM |
| Build | AGP 9.5, Gradle 9.9 | minSdk 26, targetSdk 37 |

Não há framework de injeção de dependências. Um `AppContainer` cria os objetos uma vez
e as telas o obtêm por um `CompositionLocal` (`LocalContainer`). O grafo tem cerca de
dez objetos, e Hilt ou Koin acrescentariam processamento de anotações e conceitos sem
ganho real ([ADR-0001](ADR/0001-modulos-e-injecao-manual.md)).

## Camadas no aplicativo

```
app/src/main/java/app/mnemosyne/
├── AppContainer.kt            composição manual dos objetos
├── MainActivity.kt
├── data/
│   ├── CourseImporter.kt      cópia limitada → leitura/validação → instalação → transação
│   ├── CourseMapping.kt       modelo do pacote ↔ entidades (cartões guardados como JSON)
│   ├── CourseFiles.kt         layout dos arquivos privados
│   ├── Repositories.kt        Library, Study, Flashcard
│   ├── Stats.kt               cálculo das estatísticas (função pura + repositório)
│   ├── BackupManager.kt       exportar/restaurar
│   ├── Settings.kt            preferências (DataStore)
│   └── db/                    entidades, DAOs, banco
├── srs/SpacedRepetition.kt    interface do agendador + implementação FSRS
└── ui/
    ├── MnemosyneApp.kt        navegação, abas, importação (SAF)
    ├── theme/                 cores, tipografia, tons semânticos
    ├── components/            componentes comuns, ícones vetoriais próprios, carregador de imagens
    ├── home/ library/ course/ reader/ review/ progress/ settings/
    └── visual/VisualRenderer.kt   motor visual declarativo
```

- **Telas**: cada tela tem um `ViewModel` que expõe o estado (Flow do Room convertido
  com `stateIn`, ou estado Compose para interações locais) e recebe eventos.
- **Composables**: não acessam o banco diretamente.
- **Regras puras**, como a correção das perguntas (`Grading`) e o cálculo das
  estatísticas (`StatsCalculator`), ficam fora dos ViewModels e são testadas
  isoladamente.

## Persistência

### Duas famílias de tabelas

O banco separa o conteúdo dos dados do estudante
([ADR-0004](ADR/0004-separacao-conteudo-e-dados-do-estudante.md)).

| Família | Tabelas | Comportamento numa reimportação |
|---|---|---|
| Conteúdo | `courses`, `modules`, `lessons`, `cards`, e as linhas de `flashcards` com origem `IMPORTED` | Substituído por inteiro dentro de uma transação |
| Estudante | `course_user_state` (favorito, categoria própria, último acesso), `user_categories`, `lesson_progress` (posição, conclusão, compreensão declarada), `question_attempts`, `reflections`, `bookmarks`, `srs_state`, `review_logs`, flashcards com origem `USER` | Nunca tocado pela importação |

As tabelas do estudante referenciam o conteúdo **por identificador**, como
`courseId`, `lessonId` e `cardId`, e não por chave estrangeira. Assim, apagar ou
substituir o conteúdo não apaga o histórico em cascata. Os identificadores são escritos
pelo autor do pacote, e a especificação exige que se mantenham estáveis entre versões
([COURSE_PACKAGE_SPEC.md](COURSE_PACKAGE_SPEC.md#8-atualização-de-cursos)).

Outros detalhes:

- Os cartões são guardados como JSON compacto (`cards.json`), com uma coluna
  `searchText` de texto simples para a busca.
- A busca usa `LIKE '%termo%'`, suficiente para algumas centenas de cursos. FTS fica
  para depois ([ROADMAP.md](ROADMAP.md)).
- O identificador de um flashcard importado é `<courseId>/<id do pacote>`, o que evita
  colisões entre cursos e mantém estável o estado FSRS entre versões.

### Arquivos

```
files/courses/<courseId>/assets/...     imagens validadas da versão atual
files/packages/<courseId>.mnemosyne     pacote original, usado no backup
cache/import-<uuid>/                    área de preparação, apagada ao fim de cada importação
```

## Fluxo de importação

```
Uri (SAF) ─► cópia limitada a 200 MB para cache/import-<uuid>/package.bin
          ─► PackageReader
               • ZIP ou JSON? (bytes iniciais, não a extensão)
               • caminhos (lista de permissão), duplicatas, limites por entrada e totais,
                 taxa de compressão, tipo real e dimensões das imagens
               • profundidade do JSON → parse → migração de versão → decodificação estrita
               • PackageValidator: ids, referências, coerência das perguntas, visuais
          ─► Falha: lista de erros e avisos compreensíveis; nada é alterado
          ─► Sucesso:
               • assets instalados (troca de diretório)
               • pacote original guardado
               • transação: substitui o conteúdo e sincroniza os flashcards importados
               • ativa flashcards novos de aulas já concluídas
```

Detalhes de segurança em [SECURITY.md](SECURITY.md).

## Revisão espaçada

O aplicativo depende apenas da interface `SpacedRepetitionScheduler`:

- `newState`, `review`, `retrievability` e `preview`;
- um `SrsState` próprio (fase, passo, estabilidade, dificuldade, vencimento, repetições
  e lapsos).

A implementação atual, `FsrsSpacedRepetition`, converte esse estado de e para os tipos
da biblioteca `java-fsrs` e usa os parâmetros padrão. A retenção desejada (0,80–0,95)
vem das preferências, e o agendador é recriado quando ela muda. Cada revisão grava uma
linha em `review_logs` com a avaliação, o estado anterior e o tempo de resposta, o que
permite otimizar parâmetros por pessoa no futuro.

Um flashcard importado só recebe estado FSRS, e portanto só entra na fila, quando a
aula indicada em `lessonId` é concluída
([ADR-0007](ADR/0007-flashcards-entram-apos-a-aula.md)). Um flashcard sem `lessonId`
entra quando qualquer aula do curso é concluída. Um flashcard criado pelo estudante
entra imediatamente.

## Interface

- **Leitor**: `VerticalPager` do Compose com uma página por cartão e uma página final
  de conclusão.
  - Cartões longos rolam internamente. Um `NestedScrollConnection` impede que o
    impulso do fling interno "vaze" e troque de cartão sem intenção.
  - Nunca há avanço automático.
  - A posição é salva a cada troca de página.
- **Motor visual**: `VisualRenderer` desenha cada tipo de visual com layouts e `Canvas`
  do Compose ([VISUAL_ENGINE_SPEC.md](VISUAL_ENGINE_SPEC.md)).
- **Tema**:
  - claro ou escuro (ou do sistema) e escala de texto de 85% a 160%, aplicada sobre a
    escala do sistema;
  - fonte de leitura serifada ou sem serifa;
  - opção de reduzir movimento, que desliga as transições animadas.
  - Os pacotes nunca trazem cores, apenas tons semânticos (`accent`, `sage`...) que o
    tema converte em cores. Mudar a identidade visual muda todos os cursos de uma vez.
- **Acessibilidade**:
  - descrições de conteúdo nos ícones e visuais (o `alt` é obrigatório no formato);
  - títulos marcados como `heading`;
  - alvos de toque de 48 dp e contraste do tema conferido nas capturas.
  - O TalkBack real ainda não foi testado (ver [ROADMAP.md](ROADMAP.md)).

## Testes

| Suíte | Onde | O que cobre |
|---|---|---|
| `PackageReaderTest`, `UtilitiesTest` | `:coursepackage` | Leitura do demo, ZIP Slip, nomes inseguros, duplicatas, bomba de descompressão, limites, imagens falsas, JSON profundo, campos e tipos desconhecidos, mensagens de erro, migração e versão mais nova, validação semântica, marcação inline, `path data` |
| `DataLayerTest` | `:app` (Robolectric + Room em memória) | Importação e rejeição, atualização que preserva o histórico, ativação de flashcards, aviso de versão anterior, flashcards do usuário, estatísticas, backup e restauração |
| `FsrsSchedulerTest` | `:app` | Integração com `java-fsrs`: estados, intervalos crescentes, lapsos, retenção desejada |
| `AppScreensTest` | `:app` (Robolectric + Compose UI Test + Roborazzi) | Primeiro uso → importar demo → abrir curso. Percorre e responde **todos** os 27 cartões do demo, revisão, progresso, biblioteca e busca, flashcard a partir de cartão, configurações e tema escuro. Grava capturas |

Os testes de interface rodam com `@GraphicsMode(NATIVE)`, que desenha de verdade e
permite inspecionar as capturas. Eles não substituem testes num aparelho.
