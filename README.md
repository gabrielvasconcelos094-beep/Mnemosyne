# Mnemosyne

Mnemosyne é um aplicativo Android de estudo. Os cursos são escritos fora do
aplicativo, por exemplo por uma IA como Claude ou ChatGPT a partir de um livro ou
artigo, e importados como um pacote `.mnemosyne`. O aplicativo apresenta o curso em
cartões verticais e intercala a leitura com perguntas, autoexplicação e flashcards
revisados com FSRS.

Tudo funciona localmente e offline:

- não há IA dentro do aplicativo;
- não há conta, servidor, anúncios nem rastreamento;
- o aplicativo não pede nenhuma permissão Android, nem mesmo a de internet.

> Estado: versão 0.2.0. Ela foi verificada com testes JVM e com
> testes de interface em Robolectric. **Não** foi executada em emulador nem em aparelho
> físico. Veja [Verificação](#verificação) e [docs/ROADMAP.md](docs/ROADMAP.md).

## O que o aplicativo faz

- **Biblioteca**:
  - importação de pacotes `.mnemosyne` (ZIP) ou de um `course.json` solto;
  - busca no título e no texto das aulas;
  - favoritos, categorias próprias e progresso por curso.
- **Leitor de aulas**:
  - cartões verticais de formatos variados, que só avançam por gesto ou botão;
  - posição salva e marcadores;
  - texto longo rola dentro do cartão.
- **Prática**:
  - escolha única, múltipla escolha, verdadeiro/falso e ordenação;
  - recuperação livre, com resposta de referência e autoavaliação por critérios;
  - autoexplicação.
  - Todas as respostas têm feedback explicativo e confiança opcional.
- **Flashcards**:
  - importados com o curso, entram na revisão quando a aula correspondente é concluída;
  - criados pelo estudante, do zero ou a partir de um cartão;
  - agendamento FSRS pela biblioteca oficial `java-fsrs`.
- **Motor visual declarativo**:
  - fluxo, linha do tempo, comparação, hierarquia, ciclo, gráfico de barras, gráfico
    de linhas, espectro, pictogramas (104 ícones embutidos) e uma tela vetorial
    restrita;
  - tudo desenhado com componentes nativos do Compose, sem HTML nem scripts.
- **Progresso**:
  - acertos por propósito da pergunta;
  - confiança declarada em comparação com o desempenho;
  - conceitos difíceis e revisões. Cada número vem com uma nota sobre o que ele mede.
- **Ouvir**: leitura do cartão em voz alta pelo mecanismo de voz do Android, no idioma
  do curso.
- **Temas de leitura**: claro, sépia, escuro e preto (OLED), linhas mais espaçadas,
  duas fontes e tamanho de texto.
- **Criar curso com IA**: prompt pronto para copiar, com idioma (português, inglês,
  francês e outros), nível de explicação e tamanho dos cartões; importação do texto
  colado e cópia dos erros para a IA corrigir.
- **Backup manual**: um ZIP com os seus dados e os pacotes originais, salvo onde você
  escolher.

## Executar

Requisitos: JDK 17 ou mais recente e Android SDK (platform 37 e build-tools). O
Android Studio cuida dos dois.

```bash
./gradlew :app:assembleDebug          # APK em app/build/outputs/apk/debug/
./gradlew :app:installDebug           # instala num aparelho/emulador conectado
```

Para abrir no Android Studio, basta abrir a pasta do projeto. O módulo do aplicativo
é `app`.

### Curso de demonstração

O curso "Fundamentos da memória" (`examples/demo-course/`) já vem dentro do APK. Para
abri-lo, toque em **Abrir o curso de demonstração** na biblioteca vazia ou na tela
inicial.

O pacote é gerado a cada build pela tarefa `packageDemoCourse` e também pode ser
importado como arquivo:

```bash
./gradlew :app:packageDemoCourse
# → app/build/generated/assets/packageDemoCourse/demo/fundamentos-da-memoria.mnemosyne
```

Copie esse arquivo para o aparelho e use **Importar** na biblioteca.

## Produzir cursos com IA

**No celular:** toque em **Criar um curso com IA**. O app monta um prompt completo para
copiar ou enviar à IA e depois importa a resposta colada (**Importar o texto copiado**).
Se houver erros, o app copia uma mensagem de correção para você devolver à IA.

**No computador:**


1. Entregue à IA o arquivo [docs/AUTHORING_GUIDE.md](docs/AUTHORING_GUIDE.md), a
   especificação [docs/COURSE_PACKAGE_SPEC.md](docs/COURSE_PACKAGE_SPEC.md), o esquema
   [docs/schema/mnemosyne-course-1.1.schema.json](docs/schema/mnemosyne-course-1.1.schema.json)
   e o curso de exemplo. Junte o material de origem (livro, artigo...).
2. Peça um único arquivo `course.json`. O guia traz um prompt pronto.
3. Antes de importar, valide no computador:

   ```bash
   pip install jsonschema                       # opcional, mas recomendado
   python3 tools/validate_package.py course.json
   ```

4. Importe o `course.json` diretamente. Se o curso tiver imagens, crie um ZIP com o
   `course.json` e uma pasta `assets/` e mude a extensão para `.mnemosyne`.

A validação confere a **estrutura** do pacote, não a **veracidade** do conteúdo. O
aplicativo mostra quem produziu o curso e com quais fontes; conferir o conteúdo continua
sendo responsabilidade de quem o produziu e de quem estuda.

## Organização do repositório

```
app/                 Aplicativo Android (Compose, Room, DataStore, FSRS)
coursepackage/       Biblioteca JVM pura: modelo do formato, leitura segura, validação, migrações
examples/demo-course Curso de demonstração (course.json + assets/)
docs/                Especificações, guia de autoria, segurança, ADRs, JSON Schema
tools/               validate_package.py — validador para autores
licenses/            Licenças de recursos de terceiros (fonte Literata, OFL)
```

## Verificação

Comandos usados para verificar esta versão:

```bash
./gradlew :coursepackage:test         # formato, segurança, validação, migração
./gradlew :app:testDebugUnitTest      # dados (Room), FSRS e telas (Robolectric + Compose)
./gradlew :app:lintDebug
./gradlew :app:assembleRelease        # compila com R8 (APK não assinado)
./gradlew :app:recordRoborazziDebug   # capturas de tela em app/build/outputs/roborazzi/
```

Os testes de interface rodam na JVM com Robolectric, que reproduz o Android mas não é
um aparelho real. Animações, desempenho, gestos de toque reais e o TalkBack ainda
precisam ser conferidos num dispositivo.

## Documentação

| Documento | Conteúdo |
|---|---|
| [ARCHITECTURE.md](docs/ARCHITECTURE.md) | Módulos, camadas, banco de dados, fluxo de importação |
| [PRODUCT_SPECIFICATION.md](docs/PRODUCT_SPECIFICATION.md) | Telas, comportamentos e regras do produto |
| [LEARNING_FRAMEWORK.md](docs/LEARNING_FRAMEWORK.md) | Evidências usadas, seus limites e como viraram decisões |
| [COURSE_PACKAGE_SPEC.md](docs/COURSE_PACKAGE_SPEC.md) | Especificação do formato `.mnemosyne` 1.1 |
| [VISUAL_ENGINE_SPEC.md](docs/VISUAL_ENGINE_SPEC.md) | Visuais declarativos e tons |
| [AUTHORING_GUIDE.md](docs/AUTHORING_GUIDE.md) | Como pedir um curso a uma IA, com regras e prompt |
| [SECURITY.md](docs/SECURITY.md) | Modelo de ameaças e defesas da importação |
| [ROADMAP.md](docs/ROADMAP.md) | O que existe, o que falta e em que ordem |
| [ADR/](docs/ADR/) | Registros de decisões de arquitetura |

## Licenças de terceiros

- A fonte Literata (pasta `licenses/`) é distribuída sob a SIL Open Font License 1.1.
- Os pictogramas são Material Symbols do Google, sob a Apache License 2.0.
- O agendamento usa `java-fsrs` (open-spaced-repetition, licença MIT).
- As demais dependências são bibliotecas AndroidX/Kotlin sob a Apache License 2.0.
