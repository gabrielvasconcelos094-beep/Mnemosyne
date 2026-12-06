# ADR-0008 — Pictogramas embutidos, escolhidos por nome

- **Estado**: aceito (versão 0.2, formato 1.1)

## Contexto

Depois de usar cursos gerados por IA, o pedido foi por mais ilustrações. Uma IA de
chat escreve JSON, mas em geral não entrega arquivos de imagem. Ela também desenha mal
ilustrações vetoriais coordenada por coordenada. Os visuais semânticos (fluxo,
comparação...) resolvem diagramas, mas não dão a imagem simples que ajuda a reconhecer
uma ideia de relance.

## Decisão

- O app embute 104 pictogramas (Material Symbols, Apache 2.0) com nomes curtos em
  inglês (`brain`, `book`, `globe`...).
- O pacote escolhe um ícone pelo **nome**:
  - no visual novo `icons`;
  - no campo `icon` de fluxo, ciclo, linha do tempo, comparação e hierarquia;
  - na forma `icon` do `canvas`.
- Nome desconhecido gera **aviso**, não erro, e o ícone é omitido. Uma IA que inventa
  um nome não faz o curso inteiro ser recusado.
- A lista de nomes fica em `IconLibrary` (`:coursepackage`). Testes garantem que ela é
  a mesma do prompt e que todos os caminhos são dados de caminho válidos.

## Alternativas descartadas

- **Emoji**: a aparência muda entre aparelhos e versões do Android, e muitos emoji são
  decorativos ou culturalmente ambíguos.
- **SVG enviado pelo pacote**: superfície de ataque e desenhos inconsistentes (ver
  [ADR-0006](0006-visuais-semanticos-e-tons.md)).
- **Biblioteca `material-icons-extended`**: dependência grande para usar cerca de 100
  ícones, e o pacote está descontinuado pelo Google.
- **Gerar imagens no app**: exigiria IA ou rede, fora do propósito do projeto.

## Consequências

- O pacote continua sem desenhos executáveis ou importados: o desenho vem do app.
- O formato passa a 1.1 (aditivo). Pacotes 1.0 continuam válidos.
- O vocabulário visual é limitado a 104 ideias genéricas. Ilustrações específicas
  (um mapa, um órgão) continuam exigindo `canvas` ou imagens em arquivo.
- O APK cresce cerca de 40 KB de texto de caminhos.
