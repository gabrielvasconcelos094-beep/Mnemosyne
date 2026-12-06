# ADR-0004 — Conteúdo e dados do estudante separados, ligados por identificador

- **Estado**: Aceito
- **Data**: 2026-12

## Contexto

Cursos produzidos por IA serão **corrigidos e regenerados** com frequência: uma
pergunta mal formulada, uma referência errada, um módulo a mais. A especificação exige
que uma atualização de conteúdo não apague o histórico de aprendizagem.

Num esquema relacional "normal", tentativas, marcadores e estado de revisão teriam
chaves estrangeiras para os cartões. Substituir o conteúdo apagaria (em cascata) ou
bloquearia (por restrição) o histórico.

## Decisão

- Há duas famílias de tabelas:
  - **conteúdo**: cursos, módulos, aulas, cartões e flashcards importados;
  - **estudante**: progresso, tentativas, autoexplicações, marcadores, estado FSRS,
    registros de revisão, flashcards próprios, favoritos e categorias.
- As tabelas do estudante referenciam o conteúdo **por identificador textual**
  (`courseId`, `lessonId`, `cardId`, `flashcardId`), **sem chave estrangeira**.
- Uma importação substitui o conteúdo do curso numa transação e não toca nas tabelas
  do estudante.
- Os identificadores são **escritos pelo autor** e devem ser estáveis entre versões.
  A especificação e o guia de autoria dizem isso explicitamente.
- O id de um flashcard importado é composto (`<courseId>/<id>`), para que o estado
  FSRS sobreviva às atualizações e não colida entre cursos.

## Alternativas consideradas

- **Ids gerados pelo app** (UUID por cartão) com correspondência heurística entre
  versões, por título ou texto: frágil e imprevisível. Uma pergunta reescrita perderia
  o histórico sem aviso.
- **Versionar o conteúdo** e manter as versões antigas: mais complexo, e o estudante
  não ganha nada com cartões que não existem mais.

## Consequências

- (+) Atualizar um curso é só importar de novo. O teste
  `DataLayerTest.updatingContentPreservesLearningHistory` cobre esse caso.
- (+) Um backup pode guardar só os dados do estudante e os pacotes originais. O
  conteúdo é reconstruído reimportando.
- (−) Podem existir **dados órfãos**: tentativas de um cartão removido. Eles
  continuam contando nas estatísticas do curso, o que é desejável, porque a tentativa
  aconteceu. São apagados junto com o curso.
- (−) A integridade depende de o autor manter os ids. Se um id for reutilizado para
  outro cartão, o histórico do antigo passa a ser atribuído ao novo. O guia de autoria
  proíbe essa prática, mas o app não consegue detectá-la.
