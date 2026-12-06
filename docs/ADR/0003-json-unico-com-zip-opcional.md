# ADR-0003 — Pacote = um `course.json`, com ZIP opcional para imagens

- **Estado**: Aceito
- **Data**: 2026-12

## Contexto

A proposta inicial era um ZIP `.mnemosyne` com `manifest.json`, `course.json`,
`sources.json`, `flashcards.json`, `visuals/` e `assets/`.

O produtor principal dos pacotes é uma **IA de chat**. Ela escreve texto muito bem, mas:

- normalmente não consegue gerar um arquivo ZIP;
- erra com mais frequência ao manter a coerência de identificadores entre vários
  arquivos produzidos em momentos diferentes;
- às vezes "esquece" um dos arquivos.

O usuário, por sua vez, precisa revisar, validar e transportar o pacote com o mínimo de
passos.

## Decisão

- Todo o conteúdo fica em **um único documento JSON** (`course.json`): metadados,
  módulos, aulas, cartões, perguntas, visuais declarativos, flashcards e fontes.
- O aplicativo aceita esse arquivo **solto** ou dentro de um **ZIP `.mnemosyne`** que
  acrescenta `assets/` com imagens.
- O "manifesto" (`format`, `formatVersion`, `id`, `version`) fica na raiz do mesmo
  documento.
- Visuais ficam **no cartão** onde são usados, e não num diretório separado.

## Alternativas consideradas

- **Estrutura proposta com vários arquivos**: rejeitada pelos motivos acima. Separar
  arquivos traria vantagem para edição manual de cursos enormes, mas esse não é o caso
  de uso principal.
- **Um arquivo por aula**: mesmo problema, ampliado.
- **YAML ou Markdown com front matter**: mais agradáveis de escrever à mão, mas com
  ambiguidades de parsing (indentação, tipos implícitos) e sem um padrão de esquema tão
  difundido quanto o JSON Schema. IAs produzem JSON estrito de forma confiável quando
  há um esquema.

## Consequências

- (+) Um único arquivo para colar, enviar, validar (`tools/validate_package.py`) e
  importar.
- (+) Todas as referências cruzadas são verificáveis num só documento.
- (+) O JSON Schema formal (`docs/schema/`) e o modelo Kotlin descrevem a mesma
  estrutura.
- (−) Cursos muito longos podem exceder o tamanho de uma resposta da IA. O guia de
  autoria descreve a produção por partes, com montagem no final. O limite de 12 MB do
  `course.json` está muito acima do que um curso de texto atinge.
- (−) Imagens exigem um passo manual (criar o ZIP).
