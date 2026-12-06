# ADR-0002 — Kotlin, Jetpack Compose, Room e DataStore

- **Estado**: Aceito
- **Data**: 2026-12

## Contexto

A proposta inicial era Android nativo com Kotlin, Compose e Room, mas o usuário pediu
que nada fosse aceito sem avaliação. As alternativas eram:

- multiplataforma (Flutter, React Native, Kotlin Multiplatform com Compose
  Multiplatform);
- outra persistência (SQLDelight, arquivos JSON).

## Decisão

Manter a proposta:

- **Kotlin** e **Jetpack Compose** (Material 3, com tema próprio) para a interface;
- **Room** para os dados estruturados;
- **DataStore Preferences** para as preferências;
- **kotlinx.serialization** para o JSON;
- versões verificadas na época da implementação, listadas em
  `gradle/libs.versions.toml`.

## Motivos

- O alvo é **só Android**. Multiplataforma traria uma camada a mais sem público que a
  justifique.
- **Compose** é o toolkit atual do Android. O leitor precisa de layouts muito variados
  (cartões montados a partir de blocos) e de desenho próprio (o motor visual), e o
  Compose faz as duas coisas com o mesmo modelo (`Layout` e `Canvas`). As APIs de
  acessibilidade (`semantics`) cobrem o necessário.
- **Room**:
  - os dados são relacionais (cursos → aulas → cartões; tentativas por cartão;
    revisões por flashcard) e precisam de consultas agregadas para as estatísticas e
    de transações para a importação;
  - Room dá SQL verificado em compilação, Flow reativo e exportação do esquema para
    migrações;
  - SQLDelight seria igualmente adequado; Room foi escolhido por ser a recomendação
    oficial e pela integração com as bibliotecas Jetpack.
- **kotlinx.serialization**:
  - modelo fechado com polimorfismo por discriminador e modo estrito (campo
    desconhecido é erro), sem reflexão;
  - Moshi e Gson usam reflexão ou exigiriam mais configuração para o mesmo rigor.

## Consequências

- (+) Uma única linguagem, testes JVM com Robolectric para a interface.
- (−) O build Android é pesado (AGP, KSP). Na nuvem de desenvolvimento usada, o
  `dl.google.com` precisou ser liberado e o Maven Central sofreu limites de taxa; o
  projeto usa o espelho do Google para o Maven Central (`settings.gradle.kts`).
- (−) O `compileSdk` 37 exigiu a forma `compileSdk { version = release(37) { minorApiLevel = 2 } }`
  da AGP 9 (ver `app/build.gradle.kts`).
