# ADR-0005 — FSRS pela biblioteca oficial `java-fsrs`, atrás de uma interface

- **Estado**: Aceito
- **Data**: 2026-12

## Contexto

A especificação sugeria o FSRS e alertava para não "improvisar um algoritmo que afirme
implementar FSRS sem seguir sua especificação". O FSRS tem implementações oficiais,
mantidas pelo projeto open-spaced-repetition, em várias linguagens, inclusive
`java-fsrs` (licença MIT), publicada no Maven Central como
`io.github.open-spaced-repetition:fsrs`.

## Decisão

- Usar `java-fsrs` 1.0.0 com os **parâmetros padrão** e a retenção desejada
  configurável (80%–95%; padrão 90%).
- O app depende apenas da interface própria `SpacedRepetitionScheduler`
  (`newState`, `review`, `retrievability`, `preview`) e de um `SrsState` próprio,
  persistido em `srs_state`. `FsrsSpacedRepetition` faz a conversão.
- Cada revisão é registrada em `review_logs` (avaliação, estado antes e depois, tempo
  de resposta), o que permite otimizar parâmetros no futuro ou trocar de algoritmo.

## Alternativas consideradas

- **Implementar o FSRS à mão**: arriscado (fórmulas, passos de aprendizado, fuzz,
  versões FSRS-4.5/5/6) e exatamente o que a especificação pedia para evitar.
- **SM-2** (o algoritmo clássico do Anki): simples, mas pior em estimar intervalos e
  sem modelo de recuperabilidade.
- **Repetição em caixas (Leitner)**: simples e substituível, mas desnecessário quando
  há uma implementação oficial do FSRS disponível.

## Lição registrada

O `java-fsrs` 1.0.0 traz o Jackson (`jackson-databind` e `jackson-datatype-jsr310`)
como dependência de tempo de execução. Ele é usado apenas pelos métodos auxiliares de
conversão para JSON, que o Mnemosyne não usa, porque persiste o estado nas próprias
tabelas. A tentativa de excluir o Jackson para reduzir o APK falhou: classes do
`java-fsrs`, como `Card`, referenciam o Jackson, e a verificação de classes na carga exige
que ele exista.

A dependência foi mantida, e os testes `FsrsSchedulerTest` cobrem a integração. Na
release, o R8 remove o código do Jackson que não é alcançado, e o `proguard-rules.pro`
silencia os avisos sobre integrações opcionais do Jackson que não existem no Android.

## Consequências

- (+) O agendamento segue a implementação de referência, e as atualizações chegam por
  troca de versão.
- (+) A interface isola o resto do app: UI e banco não conhecem tipos do `java-fsrs`.
- (−) Jackson aumenta o APK de debug. Na release, o R8 o remove por ser inalcançável
  (o `ObjectMapper` não consta no mapeamento); o APK release não assinado tem cerca de
  2,6 MB.
- (−) O `java-fsrs` é compilado com Lombok e referencia anotações que não existem no
  Android; o `proguard-rules.pro` ignora `lombok.Generated` e `lombok.NonNull`, sem as
  quais o R8 falha.
- (−) Os parâmetros padrão não são personalizados. A otimização por usuário está no
  roadmap e só faz sentido com histórico suficiente.
