# Fundamentação pedagógica

Este documento registra quais evidências sobre aprendizagem orientaram o Mnemosyne,
com que grau de confiança e como cada uma virou uma decisão concreta. Também registra o
que **não** se sabe.

## Como ler este documento

- **Verificado**: o trabalho existe, e os dados citados foram conferidos no resumo, no
  texto ou em fontes que reproduzem o texto. A fonte consultada é indicada.
- **A confirmar**: o número veio de resumo ou de divulgação secundária e não foi lido
  no texto integral. O dado fica marcado assim.
- Tamanhos de efeito de meta-análises são **médias** de estudos com materiais,
  populações e medidas diferentes. Eles indicam a direção e a ordem de grandeza, não o
  quanto *você* vai lembrar. O aplicativo não usa esses números para prometer nada ao
  estudante.

Uma ressalva geral: a maior parte da pesquisa foi feita com estudantes (da escola à
universidade), em sessões de laboratório ou de sala de aula e com materiais curtos. O
Mnemosyne se destina a adultos que estudam sozinhos, por conta própria, materiais longos
e variados. Aplicar os resultados a esse contexto é uma extrapolação razoável, mas é
extrapolação.

## Síntese das decisões

| Evidência | Força | Decisão no Mnemosyne |
|---|---|---|
| Prática de recuperação (testar-se) | Forte | Perguntas dentro das aulas; recuperação livre; flashcards; página de conclusão lembra quem pulou as perguntas |
| Prática distribuída / espaçada | Forte | FSRS para flashcards; flashcards importados entram após a aula |
| Feedback informativo | Forte, mas heterogênea | Toda pergunta tem explicação; feedback por opção; link para o cartão relacionado; o validador avisa quando falta explicação |
| Autoexplicação | Moderada a boa | Cartão `reflection` com pista, explicação de referência e critérios |
| Prática intercalada | Moderada, condicionada | Recomendada para autores em cursos de solução de problemas; não forçada pelo app |
| Design multimídia | Moderada, varia por princípio | Visuais nativos junto do texto, legendas, sem decoração; `alt` obrigatório |
| Metacognição / calibração | Moderada | Confiança opcional antes de verificar; comparação entre confiança e acerto e entre compreensão declarada e acerto |
| Microlearning como formato | Fraca a moderada, heterogênea | Aulas curtas e cartões, mas sem limitar a profundidade nem o tamanho dos cartões |

## As evidências

### Prática de recuperação

- **Dunlosky et al. (2013)**:
  - avaliaram dez técnicas de estudo;
  - classificaram *practice testing* e *distributed practice* como de **alta
    utilidade**: elas beneficiam aprendizes de idades e níveis diferentes, em muitos
    tipos de tarefa e também em contextos educacionais;
  - classificaram releitura, grifar e resumir como de **baixa utilidade**. *Verificado
    (resumo e texto).*
- **Roediger & Karpicke (2006)**: estudantes leram textos curtos e depois os
  releram ou fizeram testes de recordação livre.
  - Num teste **5 minutos** depois, reler foi melhor.
  - **Após 2 dias e após 1 semana**, o padrão se inverteu e quem havia se testado
    lembrava mais. *Verificado no padrão; as porcentagens exatas não foram conferidas e
    por isso não são citadas.*
  - A inversão importa para o produto. **A sensação de aprender ao reler engana**, e
    um app que otimiza o "fluxo" de leitura pode piorar a retenção.
- **Carpenter, Pan & Butler (2022)**:
  - revisão sobre espaçamento e recuperação;
  - os autores observam que as duas técnicas são subutilizadas, em parte por crenças
    falsas sobre como se aprende e porque os resultados contrariam a intuição.
    *Verificado (resumo).*
- **Ruitenburg et al. (2026)**:
  - meta-análise de três níveis com estudos experimentais em **salas de aula reais**
    (alunos de 6 a 18 anos, material do currículo);
  - efeitos médios de g ≈ 0,37 para recuperação, 0,20 para prática distribuída e 0,40
    para intercalação. *A confirmar: valores do resumo e de divulgação; o texto
    integral não foi lido.*
  - É a fonte mais próxima de "condições reais" da lista, mas trata de crianças e
    adolescentes na escola.

**Decisões**:

- Perguntas no meio da aula, e não só no final.
- Tipos de pergunta que pedem **produção**, e não só reconhecimento. A recuperação
  livre aparece no curso de exemplo e é recomendada no guia de autoria.
- O app não obriga a responder, mas a página de conclusão diz, sem culpa, que tentar
  recuperar ajuda mais do que reler.
- Na revisão, a resposta só aparece depois de "Mostrar resposta", e a tela inicial
  lembra que a tentativa é o que conta.

### Prática distribuída e repetição espaçada

- **Evidência**: as mesmas fontes (Dunlosky 2013, Carpenter 2022, Ruitenburg 2026)
  sustentam o espaçamento. O efeito em sala de aula estimado por Ruitenburg (g ≈ 0,20)
  é menor do que o de laboratório. *A confirmar, como acima.*
- **O algoritmo**: o FSRS (Free Spaced Repetition Scheduler) é um algoritmo aberto,
  mantido pelo projeto open-spaced-repetition. Ele modela a memória de cada cartão por
  **estabilidade**, **dificuldade** e **recuperabilidade** e agenda a próxima revisão
  para quando a probabilidade estimada de lembrar cair até a retenção desejada.
- **Uso no app**:
  - o FSRS é usado pela biblioteca oficial em Java (`java-fsrs` 1.0.0, MIT), com os
    parâmetros padrão; não há reimplementação ([ADR-0005](ADR/0005-fsrs-via-java-fsrs.md));
  - a retenção desejada é ajustável entre 80% e 95%, e o app explica que valores mais
    altos implicam mais revisões;
  - os registros de revisão são guardados para permitir, no futuro, otimizar os
    parâmetros com o histórico de cada pessoa.
- **Limite**: os parâmetros padrão foram ajustados em grandes coleções de usuários de
  flashcards. Para uma pessoa específica são uma aproximação, e a otimização pessoal só
  faz sentido após centenas de revisões.
- **Momento de entrada**: flashcards importados só entram na revisão **depois** que a
  aula correspondente é concluída
  ([ADR-0007](ADR/0007-flashcards-entram-apos-a-aula.md)). Revisar um cartão sobre algo
  que ainda não se estudou não é recuperação; é adivinhação.

### Feedback

- **Wisniewski, Zierer & Hattie (2020)**:
  - meta-análise de 435 estudos (994 tamanhos de efeito, N > 61.000);
  - efeito médio **d = 0,48**, com **heterogeneidade significativa**;
  - o feedback é mais eficaz quanto mais **informação** contém;
  - elogio, punição e recompensas tiveram efeitos baixos. *Verificado.*
- **Decisões**:
  - Toda pergunta mostra uma explicação depois da resposta, seja ela certa ou errada.
  - Cada opção pode ter um feedback específico que explique o equívoco que ela
    representa.
  - `reviewCardId` liga o erro ao conteúdo correspondente.
  - O validador emite um aviso pedagógico quando uma pergunta não tem explicação.
  - Não há elogios genéricos, confete nem pontos.
- **Hipercorreção, de Butterfield & Metcalfe (2001)**: erros cometidos com **alta
  confiança** tendem a ser corrigidos melhor após feedback do que erros de baixa
  confiança, um efeito replicado depois. Por isso a tela de progresso destaca os erros
  confiantes como bons pontos de revisão, e não como motivo de vergonha. *Verificado
  por referência bibliográfica e descrições secundárias consistentes; os números do
  artigo não foram lidos.*

### Autoexplicação

- **Evidência**:
  - **Bisra et al. (2018)**: meta-análise de 69 tamanhos de efeito (64 relatórios),
    com efeito médio **g = 0,55** para intervenções que induzem a autoexplicação.
    *Verificado.*
  - Dunlosky (2013) classifica a autoexplicação como de utilidade **moderada**, porque
    a evidência em contextos educacionais era mais limitada e a técnica pode tomar
    tempo.
- **Decisões**:
  - O cartão `reflection` pede uma explicação com as próprias palavras.
  - A pista é opcional, e a explicação de referência com critérios só aparece depois
    de tentar.
  - O cartão não é corrigido nem conta na taxa de acerto, porque não há como avaliar
    texto livre sem IA e uma correção falsa seria pior do que nenhuma.

### Prática intercalada

- **Evidência**:
  - Dunlosky (2013) classifica a intercalação como de utilidade moderada. A evidência
    se concentra em matemática e em discriminação de categorias, como estilos de
    pintores.
  - Ruitenburg et al. (2026) relatam que, em sala de aula, a intercalação ajudou com
    feedback **ausente ou adiado**, mas não com feedback **imediato**. *A confirmar.*
- **Decisões**:
  - O app não embaralha questões de aulas diferentes por conta própria.
  - O guia de autoria recomenda intercalar tipos de problema quando o curso exige
    distinguir quando aplicar cada ideia.
  - A combinação de intercalação com feedback imediato, que o app usa, merece cautela
    e está registrada no roadmap como questão aberta.

### Design multimídia e carga cognitiva

- **Noetel et al. (2022)**:
  - revisão de revisões ("meta-meta-análise") com 29 revisões, 1.189 estudos e 78.177
    participantes;
  - **onze** princípios de design tiveram efeito positivo significativo na
    aprendizagem, e **cinco** melhoraram a gestão da carga cognitiva;
  - os maiores benefícios foram para legendas em vídeos de segunda língua,
    contiguidade (texto perto da imagem correspondente, no espaço e no tempo) e
    sinalização (destacar o essencial). *Verificado no resumo; os efeitos por
    princípio não foram conferidos.*
- **Decisões**:
  - Visuais ficam no mesmo cartão que o texto que explicam (contiguidade), com legenda.
  - Os blocos `callout` de tipo `key` e o negrito servem para sinalizar.
  - O guia de autoria proíbe visuais decorativos ("só use um visual se ele explicar
    algo que o texto sozinho explica pior").
  - Visuais semânticos (fluxo, linha do tempo...) usam a tipografia e o espaçamento do
    app, o que dá coerência visual e reduz o ruído.
- **Mais ilustrações, mas não decorativas** (versão 0.2):
  - O "princípio multimídia" diz que palavras com imagens ensinam melhor do que só
    palavras, mas o próprio Mayer ressalta que acrescentar imagens não garante ganho:
    o efeito depende de a imagem representar o conteúdo
    ([Mayer, resumo dos princípios](https://www.unh.edu/teaching-learning-resource-hub/sites/default/files/media/2023-06/itow-research-based-principles-for-designing-multimedia-instruction-mayer.pdf)).
  - Detalhes sedutores (imagens ou textos interessantes, mas irrelevantes) prejudicam
    a aprendizagem com efeito pequeno a moderado (Rey, 2012; Sundararajan & Adesope,
    2020; ver o [resumo na Wikipédia](https://en.wikipedia.org/wiki/Seductive_details)).
    *Verificado em fontes secundárias.*
  - **Decisão**: o prompt pede cerca de um visual a cada 2 ou 3 cartões de conteúdo,
    escolhido pelo tipo de ideia (processo, contraste, categorias...), e proíbe os
    decorativos. Os pictogramas servem para reconhecer a ideia de relance, não para
    enfeitar. A proporção "1 a cada 2 ou 3" é uma escolha de produto, **não** um
    número tirado da literatura.
- **Segmentação**: aprender em segmentos curtos e no próprio ritmo tem efeito pequeno a
  médio em retenção e transferência numa meta-análise de 56 estudos
  ([Rey et al., 2019](https://www.doi.org/10.1007/S10648-018-9456-4)), sobretudo com
  material complexo e estudantes iniciantes. Os estudos tratam sobretudo de animações e
  apresentações multimídia, não de cartões de texto: aplicar o resultado a cartões é uma
  **extrapolação razoável**, não uma evidência direta.
- **Estilo conversacional**: texto em estilo conversacional teve efeitos pequenos a
  moderados em retenção (d = 0,30) e transferência (d = 0,54) numa meta-análise
  ([Ginns, Martin & Marsh, 2013](https://researchers.westernsydney.edu.au/en/publications/designing-instructional-text-in-a-conversational-style-a-meta-ana/)),
  e o efeito some em intervenções longas (mais de 35 minutos). *Verificado no resumo.*
- **Frases curtas**: guias oficiais de linguagem simples recomendam uma ideia por frase
  e média de cerca de 15 palavras
  ([Australian Style Manual](https://www.stylemanual.gov.au/style-manual-resources/government-writing-handbook/editors-tips/sentence-length),
  [Digital.gov](https://digital.gov/guides/plain-language/writing/clear-short)). São
  recomendações de estilo, não limites testados em experimentos; reduzir só o
  comprimento não garante compreensão.
- **Exemplos e analogias**: exemplos concretos ajudam a aprender conceitos abstratos,
  desde que sejam familiares; analogias funcionam quando a fonte é bem conhecida e as
  correspondências são explicadas
  ([Gray & Holyoak, 2021](https://reasoninglab.psych.ucla.edu/wp-content/uploads/sites/273/2021/12/Gray_Holyoak.2021.pdf)).
  Um único exemplo vívido pode dificultar a transferência, por isso o prompt pede que
  se diga onde a analogia falha e há questões de transferência.

### Metacognição e calibração

- **O problema**: estudantes costumam julgar mal o que sabem, e a fluência de uma
  releitura é tomada por aprendizagem (ver Roediger & Karpicke).
- **Decisões**:
  - Confiança opcional (Chutando / Talvez / Tenho certeza) antes de verificar cada
    resposta.
  - A tela de progresso compara a taxa de acerto em cada nível de confiança.
  - Ao fim de cada aula, o estudante diz quão bem entendeu, e o app compara essa
    resposta com o acerto nas perguntas.
  - Os textos explicam que a comparação serve para ajustar o estudo, e não para
    diagnosticar a pessoa. Amostras pequenas mostram "Poucos dados".
- **Limite**: a comparação é descritiva e não foi validada como medida de calibração.

### Microlearning

- **Monib, Qazi & Apong (2025)**:
  - revisão sistemática de 40 estudos, com conclusão de efeito positivo do
    microlearning sobre resultados de aprendizagem;
  - propõem um framework de design instrucional. *Verificado no resumo.*
  - Os estudos incluídos são heterogêneos, e o framework é uma **proposta**, não algo
    testado. A revisão não mostra que dividir um conteúdo profundo em pedaços pequenos
    preserve a compreensão.
- **Decisões**:
  - A forma (aulas curtas, cartões) é usada como **ergonomia de estudo** e não como
    método em si.
  - O formato não impõe limite de palavras: cartões longos rolam internamente.
  - Desde a versão 0.2, o prompt de autoria pede por padrão **cartões curtos** (15 a
    50 palavras, uma ideia por cartão, 12 a 20 cartões por aula) e **explicação
    acessível**. O estudante pode escolher cartões médios ou longos e explicação
    equilibrada ou técnica. A mudança veio do uso real: cursos gerados com o prompt
    anterior ficaram densos demais para ler no celular.
  - O leitor mostra cartões curtos (até 45 palavras, só parágrafos e no máximo um
    visual) em letra maior e centralizados na tela.
  - Profundidade (quanto do assunto) e explicação (como é escrito) são opções
    separadas: mais profundidade significa mais cartões, não cartões mais longos.

## O que o Mnemosyne evita

- **Estilos de aprendizagem** (visual/auditivo/cinestésico): a hipótese de que adaptar
  a apresentação ao "estilo" melhora a aprendizagem não tem bom apoio empírico (Pashler
  et al., 2008), e o app não a usa.
- **Métricas que parecem diagnóstico**: não há "nível cognitivo", "QI" ou "domínio do
  assunto". As porcentagens descrevem respostas dadas no app.
- **Gamificação de presença**: sequências diárias e pontos incentivam abrir o app, e
  não aprender.
- **Correção automática falsa de respostas abertas.**

## Referências

- Bisra, K., Liu, Q., Nesbit, J. C., Salimi, F., & Winne, P. H. (2018). Inducing
  self-explanation: A meta-analysis. *Educational Psychology Review, 30*(3), 703–725.
  https://doi.org/10.1007/s10648-018-9434-x
- Butterfield, B., & Metcalfe, J. (2001). Errors committed with high confidence are
  hypercorrected. *Journal of Experimental Psychology: Learning, Memory, and Cognition,
  27*(6), 1491–1494. https://doi.org/10.1037/0278-7393.27.6.1491
- Carpenter, S. K., Pan, S. C., & Butler, A. C. (2022). The science of effective
  learning with spacing and retrieval practice. *Nature Reviews Psychology, 1*(9),
  496–511. https://doi.org/10.1038/s44159-022-00089-1
- Dunlosky, J., Rawson, K. A., Marsh, E. J., Nathan, M. J., & Willingham, D. T. (2013).
  Improving students' learning with effective learning techniques. *Psychological
  Science in the Public Interest, 14*(1), 4–58. https://doi.org/10.1177/1529100612453266
- Ebbinghaus, H. (1885). *Über das Gedächtnis*. Duncker & Humblot.
- Monib, W. K., Qazi, A., & Apong, R. A. (2025). Microlearning beyond boundaries: A
  systematic review and a novel framework for improving learning outcomes. *Heliyon,
  11*(2), e41413. https://doi.org/10.1016/j.heliyon.2024.e41413
- Murre, J. M. J., & Dros, J. (2015). Replication and analysis of Ebbinghaus' forgetting
  curve. *PLOS ONE, 10*(7), e0120644. https://doi.org/10.1371/journal.pone.0120644
  (replicação com um único participante; a curva se manteve, com um salto às 24 h).
- Noetel, M., et al. (2022). Multimedia design for learning: An overview of reviews
  with meta-meta-analysis. *Review of Educational Research, 92*(3), 413–454.
  https://doi.org/10.3102/00346543211052329
- Pashler, H., McDaniel, M., Rohrer, D., & Bjork, R. (2008). Learning styles: Concepts
  and evidence. *Psychological Science in the Public Interest, 9*(3), 105–119.
  https://doi.org/10.1111/j.1539-6053.2009.01038.x (referência conhecida, não
  reconsultada durante este desenvolvimento).
- Roediger, H. L., III, & Karpicke, J. D. (2006). Test-enhanced learning: Taking memory
  tests improves long-term retention. *Psychological Science, 17*(3), 249–255.
  https://doi.org/10.1111/j.1467-9280.2006.01693.x
- Ruitenburg, S. K., Goos, M., Lambert, G., Kirschner, P., Jarodzka, H., & Camp, G.
  (2026). A meta-analysis of the effectiveness and boundary conditions of retrieval
  practice, distributed practice, and interleaved practice in authentic school
  classrooms. *Educational Psychology Review, 38*, 137.
  https://doi.org/10.1007/s10648-026-10225-5 (valores citados a partir do resumo).
- Wisniewski, B., Zierer, K., & Hattie, J. (2020). The power of feedback revisited: A
  meta-analysis of educational feedback research. *Frontiers in Psychology, 10*, 3087.
  https://doi.org/10.3389/fpsyg.2019.03087
- FSRS: open-spaced-repetition, `java-fsrs` (MIT).
  https://github.com/open-spaced-repetition/java-fsrs
