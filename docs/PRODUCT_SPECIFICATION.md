# Especificação do produto — Mnemosyne 0.2

## Propósito

O Mnemosyne é um ambiente pessoal para estudar cursos estruturados produzidos fora do
aplicativo. A produção do conteúdo fica com uma IA externa e com quem a orienta. O
aplicativo cuida da experiência de estudo: leitura, prática de recuperação, feedback,
revisão espaçada e acompanhamento honesto do progresso.

### Princípios que orientam as decisões

1. **Aprender, não apenas consumir.**
   - Perguntas aparecem intercaladas no meio das aulas.
   - Flashcards voltam ao longo das semanas.
   - Nada no app recompensa deslizar cartões: não há sequências diárias, pontos nem
     medalhas.
2. **O conteúdo decide a forma.** Cada cartão é montado a partir de blocos (texto,
   listas, citações, definições, destaques, imagens, visuais), e não de um molde fixo.
3. **Privado e local.**
   - Não há conta, servidor, rede, anúncios nem telemetria.
   - O aplicativo não declara a permissão de internet.
4. **Transparência.**
   - O app diferencia verificar a estrutura de verificar a verdade do conteúdo.
   - Cada estatística diz o que mede e o que não mede.
5. **Calma.** Visual editorial, sem notificações, sem avanço automático, com controle
   de movimento.

### Fora do escopo, por decisão

- **IA dentro do aplicativo**, inclusive para corrigir respostas abertas. Perguntas
  abertas usam resposta de referência, critérios e autoavaliação.
- **Sincronização em nuvem e contas.** O backup é manual, num arquivo escolhido pelo
  usuário.
- **Gamificação** (pontos, sequências, rankings). Ela mede e incentiva a presença, não
  a aprendizagem, e conflita com o princípio 1.

## Navegação

São quatro abas inferiores: **Início**, **Biblioteca**, **Revisão** e **Progresso**. As
**Configurações** ("Ajustes") ficam acessíveis pelo ícone no Início. O leitor, a página do curso, a
sessão de revisão e o editor de flashcards abrem em tela cheia, sem as abas.

## Telas

### Início

- **Sem cursos**: apresentação curta, um botão para importar e um para abrir o curso de
  demonstração.
- **Com cursos**:
  - cartão "Continuar"/"Próxima aula" com a aula em andamento e o progresso;
  - bloco de revisão espaçada com o número de flashcards pendentes e "Revisar agora",
    ou "Nada pendente" com a data da próxima revisão;
  - os cursos recentes.

### Biblioteca

- A lista de cursos mostra:
  - capa (imagem do pacote ou capa tipográfica com o tom escolhido);
  - título, autores, profundidade, número de módulos e aulas, duração estimada e
    progresso.
- Filtros: Todos, Favoritos, as categorias presentes (as nove sugeridas e as criadas
  pelo usuário).
- A busca procura nos títulos dos cursos e no texto de todos os cartões. Um resultado
  dentro de uma aula abre o leitor naquele cartão.
- O botão **Importar** abre o seletor de arquivos do sistema (Storage Access Framework).
  O resultado aparece num diálogo:
  - **curso importado ou atualizado**: indica a versão anterior → nova e lista as
    observações, que são avisos pedagógicos ou de formato;
  - **pacote recusado**: lista cada erro, com o local exato no JSON e uma explicação do
    que corrigir.

### Criar curso com IA

O app não gera cursos; ele prepara o pedido para uma IA externa.

- Formulário: assunto ou material, público e observações, mais estas escolhas:
  - **idioma do curso**: português (Brasil, padrão), inglês britânico ou americano,
    francês, espanhol, alemão ou italiano. Fora do português, o estudante informa o
    próprio nível (A2, B1–B2, C1 ou "leio bem"), e o prompt pede vocabulário e frases
    nesse nível, sem traduzir o curso;
  - **explicação**: acessível (padrão), equilibrada ou técnica;
  - **tamanho dos cartões**: curtos (padrão, microlearning), médios ou longos;
  - **profundidade**: essencial, intermediário ou aprofundado;
  - **tamanho do curso**: curto, médio ou longo;
  - **ilustrações**: só os visuais do app (padrão) ou também imagens em arquivo, para
    IAs que executam código e entregam um `.mnemosyne` (ZIP).
- **Copiar prompt** / **Enviar para um app**: o prompt contém o formato completo, as
  regras pedagógicas e de honestidade, um exemplo válido e uma lista de conferência.
  Cursos longos são pedidos em partes, cada parte um curso importável.
- **Ver o prompt**: mostra o texto completo, selecionável.
- **Importar o texto copiado**: lê a área de transferência, extrai o JSON (do primeiro
  `{` ao último `}`, ignorando texto e cercas de código em volta) e importa pelo mesmo
  pipeline seguro dos arquivos.
- Quando um pacote é recusado, o diálogo oferece **Copiar os erros para a IA**: uma
  mensagem com cada problema e seu local no JSON, pedindo o arquivo corrigido completo.

### Curso

- Capa, título, subtítulo e descrição.
- Objetivos ("Ao final, você deve conseguir"), conhecimentos prévios e autores.
- Ações:
  - favorito;
  - escolher ou criar uma categoria própria, ou usar a do pacote;
  - remover o curso, com confirmação. Remover apaga o histórico do curso; o texto do
    diálogo explica que, para *atualizar*, basta importar a nova versão.
- Módulos e aulas, com o estado de cada aula (não iniciada, em andamento, concluída) e
  a duração.
- Marcadores feitos no leitor, que abrem o cartão marcado.
- Referências bibliográficas do pacote, com DOI ou URL exibidos como texto. Nenhum link
  é aberto automaticamente.
- Nota "Sobre este conteúdo": quem produziu o curso, a versão e o aviso de que a
  estrutura foi verificada, mas não a veracidade.

### Leitor de aulas

- **Navegação**:
  - um cartão por página, em rolagem vertical paginada (deslizar para cima avança);
  - botões "Anterior" e "Próximo"/"Concluir" como alternativa ao gesto, úteis com
    TalkBack e para quem prefere tocar;
  - uma barra de progresso fina mostra a posição na aula;
  - o título indica "n de N".
- **Ritmo**:
  - nunca há avanço automático;
  - um cartão longo rola por dentro, e o gesto só troca de cartão quando o texto chega
    ao fim;
  - a posição é salva a cada troca de cartão, e a aula reabre onde parou.
- **Cartões curtos** (até 45 palavras, só parágrafos e no máximo um visual) aparecem
  em letra 20% maior, centralizados na altura da tela.
- **Ações no cartão**:
  - **Ouvir**: lê o cartão em voz alta com o mecanismo de voz do próprio Android, no
    idioma do curso. Lê título, texto e o `alt` dos visuais; numa pergunta, o enunciado
    e as opções, mas nunca a ordem correta de uma ordenação. Para ao trocar de cartão.
    Se o aparelho não tiver voz para o idioma, o app avisa. Nada é enviado à internet
    pelo app (a qualidade e a disponibilidade da voz dependem do mecanismo instalado);
  - marcador (marcar/remover);
  - menu "Criar flashcard deste cartão", que abre o editor com a frente pré-preenchida
    a partir do título.
- **Página de conclusão**:
  - resultado da leitura (quantas corretas, parciais e sem resposta);
  - flashcards que entraram na revisão;
  - pergunta "Quão bem você entendeu esta aula?" (Pouco / Em parte / Bem / Muito
    bem);
  - cartões que "vale rever", ou seja, as questões erradas, com atalho;
  - próxima aula e volta ao curso.
- **Conclusão da aula**: a aula é marcada como concluída quando se chega à página de
  conclusão. Responder às perguntas não é obrigatório. O app recomenda, mas não
  bloqueia: a autonomia do estudante é um princípio do projeto.

### Tipos de cartão

| Tipo | Comportamento |
|---|---|
| Conteúdo (`content`) | Blocos livres. O `role` (introdução, conceito, contexto, teoria, exemplo, comparação, citação, ilustração, aplicação, síntese) define o rótulo superior e pequenos ajustes de layout |
| Escolha única | Opções na ordem definida pelo autor (que deve variar a posição da correta). O estudante seleciona, informa a confiança (opcional) e toca em "Verificar". O feedback mostra a resposta correta, a explicação da opção escolhida e a explicação geral |
| Múltipla escolha | Igual, com "Selecione todas as corretas". Acerto parcial conta meio ponto quando há mais acertos que escolhas erradas |
| Verdadeiro ou falso | Afirmação mais duas opções |
| Ordenação | Itens embaralhados (nunca começam na ordem certa), reordenados com botões subir/descer, que são acessíveis por leitor de tela. "Parcial" quando ao menos metade está no lugar |
| Recuperação livre | Campo de texto opcional. "Comparar com a resposta de referência" revela a resposta e a lista de critérios para marcar. O estudante se avalia: "Não lembrou", "Em parte" ou "Lembrou bem". O app sugere a avaliação a partir dos critérios marcados, mas a decisão é dele |
| Autoexplicação (`reflection`) | Pede uma explicação com as próprias palavras, com pista opcional. Depois mostra uma explicação de referência e critérios. Não é corrigida nem entra na taxa de acerto. O texto é guardado no aparelho |

Toda pergunta tem um **propósito** declarado pelo autor: `recall` (lembrar),
`understanding` (compreender), `application` (aplicar numa situação parecida) ou
`transfer` (usar numa situação diferente). As estatísticas são separadas por
propósito, para não confundir reconhecer uma definição com dominar um conceito.

Quando a resposta não está correta e a pergunta indica `reviewCardId`, o feedback
oferece "Rever o cartão relacionado", que leva ao cartão de conteúdo correspondente.

### Revisão (flashcards)

- **Lista**: todos os flashcards, com os filtros Todos / Na revisão / Aguardando aula /
  Meus / Suspensos.
- **Flashcards importados**:
  - o conteúdo não é editável, porque viria a ser sobrescrito pela próxima versão do
    curso;
  - podem ser suspensos e reativados;
  - quem está "aguardando aula" pode ser trazido para a revisão já.
- **Flashcards próprios**: editor com frente (até 500 caracteres), verso (até 2.000) e
  explicação opcional. Podem ser criados do zero ou a partir de um cartão de aula. Na
  criação a partir de um cartão, o texto do cartão de origem aparece como referência.
- **Sessão**:
  - mostra a frente; "Mostrar resposta" revela o verso;
  - as avaliações **Errei / Difícil / Bom / Fácil** mostram o próximo intervalo previsto
    pelo FSRS;
  - cartões cujo próximo passo vence em até 10 minutos voltam ao fim da fila da mesma
    sessão;
  - se só restam cartões em espera, aparece "Pausa curta" com a contagem regressiva e
    a opção "Revisar agora mesmo assim".

### Progresso

Todas as seções explicam em texto o que o número mede. Com menos de 5 dados, a seção
mostra "Poucos dados" em vez de porcentagens enganosas.

- **Atividade**: barras dos últimos 14 dias (respostas mais revisões).
- **Cursos e aulas**: iniciados e concluídos.
- **Perguntas por propósito**: acerto em lembrar, compreender, aplicar e transferir. As
  autoavaliações (recuperação livre) são mostradas como parcela do total, porque não
  são correção objetiva.
- **Confiança × desempenho**:
  - taxa de acerto para cada nível de confiança declarado (Chutando / Talvez / Tenho
    certeza);
  - quantos erros foram cometidos com "Tenho certeza", com a nota de que erros
    confiantes, quando corrigidos, costumam ser bem lembrados (efeito de
    hipercorreção).
- **Compreensão declarada × perguntas**: por aula, o que o estudante disse ao concluir
  em comparação com o acerto nas perguntas corrigidas.
- **Conceitos com dificuldade**: conceitos (marcados pelo autor) com pelo menos 2
  respostas e menos de 70% de acerto.
- **Revisão espaçada**:
  - flashcards ativos, pendentes agora e nos próximos 7 dias;
  - revisões em 7 e 30 dias;
  - proporção de revisões "não errei" em cartões maduros nos últimos 30 dias.

O aplicativo não apresenta "nível de domínio", "QI", "pontuação cognitiva" ou previsões
sobre a pessoa. As métricas descrevem respostas dadas dentro do app.

### Configurações

- **Aparência**:
  - tema: do sistema, claro, sépia (papel quente e tinta marrom, para leituras longas),
    escuro e preto (fundo totalmente preto, texto levemente atenuado);
  - linhas mais espaçadas no texto das aulas;
  - tamanho do texto (85%–160%), somado ao ajuste do sistema;
  - fonte de leitura (serifada Literata ou sem serifa);
  - reduzir movimento (também é ativado se o sistema desligou animações).
- **Estudo**:
  - perguntar a confiança antes de verificar;
  - retenção desejada do FSRS (80%–95%), com explicação do custo de mais revisões.
- **Dados**:
  - exportar backup;
  - restaurar backup, com confirmação de que substitui os dados atuais.
- **Sobre**: versão do aplicativo, versão do formato de pacote e licenças. A seção de
  dados avisa que tudo fica no aparelho, sem conta, servidor ou backup automático.

## Regras de dados

- **Atualização de curso**: importar um pacote com o mesmo `id` substitui o conteúdo e
  preserva todo o histórico (posição, respostas, autoexplicações, marcadores, estado
  FSRS, registros de revisão e categoria/favorito).
  - Flashcards importados removidos na nova versão são apagados com o seu estado.
  - Flashcards novos de aulas já concluídas entram na revisão.
  - Um aviso aparece quando a versão importada é anterior à instalada.
- **Remoção de curso**: apaga conteúdo, arquivos e todo o histórico do curso. Os
  flashcards próprios ligados ao curso também são apagados.
- **Backup**:
  - um ZIP com `learner-data.json` (todos os dados do estudante) e os pacotes originais;
  - a restauração reimporta os pacotes (validando-os de novo) e substitui os dados do
    estudante;
  - o backup é tratado como entrada não confiável, com os mesmos cuidados de um pacote.

## Acessibilidade

- Todo visual e toda imagem exigem texto alternativo (`alt`) no formato. O leitor de
  tela lê esse texto.
- Ícones têm descrição. Títulos são marcados como cabeçalhos.
- Respeito à escala de fonte do sistema, com ajuste adicional no app.
- Ordenação por botões, e não por arrastar.
- Navegação do leitor também por botões.
- Controle de movimento.
- Tons e contraste definidos no tema, para claro e escuro. Os visuais não dependem só
  de cor: rótulos acompanham as barras e as séries.

Testes com TalkBack num aparelho real ainda estão pendentes.
