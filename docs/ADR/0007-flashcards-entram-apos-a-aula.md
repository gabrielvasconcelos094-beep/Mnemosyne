# ADR-0007 — Flashcards importados entram na revisão só após a aula

- **Estado**: Aceito
- **Data**: 2026-12

## Contexto

Um curso traz dezenas ou centenas de flashcards. Se todos entrassem na fila de revisão
no momento da importação:

- o estudante veria, no primeiro dia, perguntas sobre aulas que ainda não leu;
- isso não é prática de recuperação (não há o que recuperar), mas adivinhação ou
  primeira exposição fora de contexto;
- a fila inicial seria enorme e desanimadora.

## Decisão

- Um flashcard importado só recebe estado de revisão quando a aula indicada em
  `lessonId` é **concluída**, isto é, quando o estudante chega à página de conclusão.
- Um flashcard sem `lessonId` entra quando qualquer aula do curso é concluída.
- Ao atualizar um curso, os flashcards **novos** cujas aulas já estão concluídas entram
  imediatamente (`StudyRepository.activateFlashcardsOfCompletedLessons`).
- O estudante pode trazer manualmente para a revisão um flashcard "aguardando aula"
  (tela Revisão → "Revisar já").
- Flashcards criados pelo estudante entram imediatamente.

## Alternativas consideradas

- **Todos na importação**: rejeitado pelos motivos acima.
- **Ao visualizar o cartão de origem**: os flashcards são independentes dos cartões e
  nem sempre correspondem a um cartão específico. Além disso, "ver" não é "estudar".
- **Escolha manual de cada flashcard**: trabalho demais. A escolha manual fica como
  exceção ("Revisar já" e "Suspender").

## Consequências

- (+) A primeira revisão acontece depois do primeiro contato com o assunto, como a
  prática espaçada pressupõe.
- (+) O tamanho da fila cresce com o avanço no curso.
- (−) Concluir uma aula sem lê-la (pulando até o fim) também ativa os flashcards. O app
  não tenta adivinhar se houve leitura, coerente com a autonomia do estudante.
- (−) Sem `lessonId` bem preenchido pelo autor, o comportamento é menos preciso. O guia
  de autoria pede `lessonId` em todos os flashcards.
