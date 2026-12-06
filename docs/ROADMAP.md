# Roadmap

## Estado atual — 0.2.0

### Implementado e coberto por testes automatizados

- [x] Formato `.mnemosyne` 1.0:
  - JSON único com ZIP opcional;
  - JSON Schema;
  - leitura segura, validação semântica e avisos pedagógicos;
  - mecanismo de migração;
  - validador em Python para autores.
- [x] Importação para o armazenamento privado. Atualização de curso que preserva o
  histórico. Aviso de versão anterior.
- [x] Biblioteca: busca em títulos e conteúdo, favoritos, categorias sugeridas e
  próprias, progresso.
- [x] Página do curso: objetivos, pré-requisitos, módulos e aulas, marcadores,
  referências, nota de procedência.
- [x] Leitor: cartões verticais, rolagem interna, posição salva, marcadores, conclusão
  com autoavaliação de compreensão.
- [x] Sete tipos de prática:
  - escolha única, múltipla, verdadeiro/falso e ordenação;
  - recuperação livre com autoavaliação;
  - autoexplicação;
  - todos com feedback explicativo e confiança opcional.
- [x] Flashcards importados (entram após a aula) e próprios (do zero ou a partir de um
  cartão), com FSRS pela biblioteca oficial e sessão de revisão.
- [x] Motor visual: 9 tipos, com tons semânticos e temas claro e escuro.
- [x] Estatísticas transparentes: acerto por propósito, confiança × desempenho,
  compreensão declarada × desempenho, conceitos difíceis, revisão.
- [x] Configurações (tema, fonte, tamanho, movimento, confiança, retenção) e backup
  manual.
- [x] Curso de demonstração embutido no APK e exemplo mínimo.
- [x] Tela "Criar curso com IA": prompt autossuficiente (verificado por teste contra o
  modelo do formato), envio a outros apps, importação do texto colado e cópia dos erros
  para correção pela IA.
- [x] Temas de leitura: claro, sépia, escuro e preto (OLED); linhas mais espaçadas.
- [x] Formato 1.1: visual `icons`, campo `icon` em fluxo, ciclo, linha do tempo,
  comparação e hierarquia, e forma `icon` no `canvas`, com 104 pictogramas embutidos.
- [x] Prompt de autoria com idioma (e nível no idioma), explicação, tamanho dos cartões
  e opção de imagens em arquivo; regras de microlearning (uma ideia por cartão).
- [x] Leitor: cartões curtos em letra maior e centralizados; botão "Ouvir" com o
  mecanismo de voz do aparelho.

### Não verificado ainda

- [ ] Execução em **aparelho físico ou emulador**. Esta versão foi verificada com
  testes JVM e testes de interface em Robolectric, que reproduzem o Android sem ser um
  aparelho.
  - Pendentes: desempenho do pager com cartões pesados, gestos reais, teclado,
    rotação e restauração de processo.
- [ ] **TalkBack** de ponta a ponta. As descrições existem, mas a ordem de leitura e
  os anúncios precisam de teste com leitor de tela real.
- [ ] Build **release** executada num aparelho.
  - O `assembleRelease` compila com R8 (minificação ligada), e o mapeamento confirma
    que os serializadores do formato foram mantidos.
  - O APK release nunca foi executado; erros de reflexão só apareceriam em tempo de
    execução.
- [ ] "Ouvir" não foi testado com voz real: o Robolectric não tem mecanismo de voz. Falta
  conferir num aparelho, com vozes de pt-BR, en-GB e fr-FR.
- [ ] O novo prompt ainda não foi testado com IAs reais. Falta conferir se ChatGPT,
  Claude e Gemini respeitam os limites de palavras e a frequência de visuais.
- [ ] O JSON Schema (`docs/schema/`) é mantido em paralelo ao modelo Kotlin. Os dois
  aceitam os exemplos e rejeitam os mesmos erros testados, mas não há teste automático
  que garanta a equivalência.

## Próximas prioridades

Em ordem. Cada item diz por que está nessa posição.

1. **Verificação em aparelho real e acessibilidade**: emulador e pelo menos um
   aparelho; TalkBack; fonte 200%; tema escuro; build release. Nenhuma funcionalidade
   nova vale mais do que saber que a atual funciona fora da JVM.
2. **Strings em recursos Android**. Hoje os textos da interface estão em Kotlin
   (`ui/Labels.kt` e nas telas). Isso foi rápido para uma primeira versão em
   português, mas impede tradução e pluralização correta pelo sistema.
3. **Testes de migração do banco** (Room `MigrationTestHelper`) antes da primeira
   mudança de esquema. O esquema 1 já é exportado em `app/schemas/`.
4. **Busca com FTS** (Room FTS4), quando a biblioteca crescer; hoje usa `LIKE`.
5. **Otimização dos parâmetros FSRS por usuário**, a partir dos `review_logs`. Só faz
   sentido com centenas de revisões. O optimizer oficial é em Python/Rust; avaliar uma
   porta ou rodar fora do app.
6. **Revisão das perguntas erradas**, e não só dos flashcards: reapresentar questões
   erradas de aulas concluídas em sessões espaçadas.
   - Precisa de cuidado com a interação entre intercalação e feedback imediato (ver
     [LEARNING_FRAMEWORK.md](LEARNING_FRAMEWORK.md#prática-intercalada)).
7. **Anotações livres** por cartão. A especificação inicial pedia anotações; hoje
   existem marcadores e autoexplicações salvas, mas não notas livres.
8. **Novo tipo de pergunta: associação** (ligar itens de duas colunas), desde que com
   interação acessível sem arrastar.
9. **Importação por "Abrir com"** (intent `VIEW` para `.mnemosyne`) e
   compartilhamento.
10. **Exportação de estatísticas** em CSV, para quem quiser analisar o próprio estudo.

## Ideias avaliadas e deixadas de fora

| Ideia | Motivo |
|---|---|
| IA no aplicativo (correção de respostas abertas, geração de cursos) | Fora do propósito definido: sem APIs, custos ou rede. A autoavaliação com critérios é honesta sobre o que o app consegue fazer |
| Sincronização em nuvem / contas | Contraria o princípio local-first. O backup manual cobre a troca de aparelho |
| Gamificação (sequências, pontos, medalhas) | Mede presença, não aprendizagem; pode incentivar estudar para manter a sequência |
| SVG completo, HTML ou Markdown rico nos pacotes | Superfície de ataque e fragilidade de layout; ver [ADR-0006](ADR/0006-visuais-semanticos-e-tons.md) |
| Notificações de lembrete | Possíveis no futuro, opcionais e desligadas por padrão. Exigiriam permissão de notificações |
| Vários arquivos JSON no pacote | Mais difícil para IAs produzirem de forma consistente; ver [ADR-0003](ADR/0003-json-unico-com-zip-opcional.md) |

## Questões em aberto

- **Limite de palavras como aviso de importação**: hoje o validador não avisa sobre
  cartões longos, porque cartões longos são uma escolha legítima ("Longos"). Se as IAs
  ignorarem o pedido de cartões curtos, um aviso opcional pode ajudar.

- **Ordem das opções**: hoje as opções aparecem na ordem do autor. Embaralhar evita que
  a posição da correta seja aprendida numa releitura, mas quebra cursos que usam
  "Todas as anteriores". Decidir e, se for o caso, adicionar `shuffle` opcional ao
  formato 1.1.
- **Feedback imediato vs. adiado**: o app dá feedback imediato. Há indícios de que,
  com intercalação, o feedback adiado seria melhor (Ruitenburg et al., 2026, a
  confirmar no texto integral).
- **Peso de autoavaliações** nas estatísticas: hoje entram na taxa geral, e a parcela
  autoavaliada é mostrada separadamente. Avaliar se devem ficar totalmente à parte.
