# ADR-0001 — Dois módulos Gradle e injeção de dependências manual

- **Estado**: Aceito
- **Data**: 2026-12

## Contexto

A especificação pedia uma "arquitetura moderna e modular". O app tem duas partes de
natureza bem diferente:

1. a leitura de arquivos não confiáveis, que é lógica pura, crítica para a segurança e
   reutilizável fora do Android (por exemplo, num validador de linha de comando);
2. o aplicativo em si: interface, banco e agendamento.

A modularização "por funcionalidade" (`:feature:reader`, `:feature:library`,
`:core:data`...) é comum em apps grandes com várias equipes.

## Decisão

- **Dois módulos**:
  - `:coursepackage`, biblioteca Kotlin/JVM sem nenhuma dependência Android;
  - `:app`.
- **Sem framework de injeção de dependências**: um `AppContainer` cria os
  repositórios uma vez, e a interface o acessa por um `CompositionLocal`. Os ViewModels
  recebem o container pela fábrica do `viewModel { }`.

## Alternativas consideradas

- **Módulos por funcionalidade**: rejeitado nesta fase. Com uma pessoa desenvolvendo e
  cerca de 30 arquivos de código, multiplicaria a configuração de build e os limites
  artificiais sem ganho de isolamento real.
- **Hilt**: maduro e recomendado pelo Android, mas acrescenta o processamento de
  anotações (KSP/kapt), plugins, componentes e escopos para um grafo de uns dez
  objetos sem variação por build.
- **Koin**: mais leve, mas a resolução em tempo de execução troca erros de compilação
  por erros em tempo de execução.

## Consequências

- (+) Testes do formato rodam na JVM em segundos, sem Robolectric.
- (+) A fronteira de segurança é um módulo inteiro, fácil de auditar.
- (+) O grafo de dependências é legível em um arquivo.
- (−) Trocar implementações em testes de interface exige construir o container à mão.
  Hoje os testes usam Room em memória e o container real.
- (−) Se o app crescer (várias equipes, dezenas de telas), será preciso rever essa
  decisão, e possivelmente introduzir Hilt e módulos de funcionalidade.
