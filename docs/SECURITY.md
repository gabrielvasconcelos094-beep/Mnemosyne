# Segurança

O Mnemosyne importa arquivos produzidos por terceiros, muitas vezes gerados por IA e
recebidos por mensagem ou download. **Todo pacote e todo backup são tratados como
dados não confiáveis.** Este documento descreve as ameaças consideradas, as defesas
implementadas e o que fica fora do escopo.

## Superfície de ataque

O aplicativo:

- **não tem rede**: não declara `INTERNET`, logo um conteúdo malicioso não tem para
  onde enviar dados nem de onde baixar código;
- **não pede permissões**: os arquivos chegam pelo seletor do sistema (Storage Access
  Framework), que concede acesso apenas ao arquivo escolhido;
- **não executa conteúdo**: não há WebView, interpretador de scripts, HTML, SVG
  completo nem carregamento dinâmico de código. O texto dos pacotes só passa por um
  analisador de `**negrito**` e `*itálico*`;
- **não abre links**: URLs de referências são exibidas como texto;
- tem `android:allowBackup="false"` e regras de extração de dados que excluem o
  backup automático do Android. Os dados só saem do aparelho pelo backup manual.

A superfície que resta é **a leitura dos arquivos importados**: ZIP, JSON e imagens.

## Ameaças e defesas

| Ameaça | Defesa | Onde |
|---|---|---|
| **ZIP Slip / path traversal** (`../../files/x`, `/abs`, `C:\x`) | Lista de permissão por segmento (`[A-Za-z0-9._-]{1,100}`), sem `.`/`..`, sem barras invertidas, `:`, caminhos absolutos ou caracteres de controle. Nomes inválidos **rejeitam** o pacote, sem tentativa de "consertar". Ao gravar, o caminho canônico precisa estar dentro do diretório de destino (defesa em profundidade). Ao resolver uma imagem para exibição, a mesma checagem é refeita | `SafePaths`, `PackageReader.readZip`, `CourseFiles.asset` |
| **Bomba de descompressão** | Os limites são aplicados aos **bytes realmente lidos**, e não aos tamanhos declarados no ZIP: 12 MB para o JSON, 20 MB por imagem, 300 MB no total. Entradas acima de 1 MB com taxa de compressão acima de 100:1 são rejeitadas | `PackageReader.readBounded` |
| **Arquivo enorme** | Cópia para a área privada limitada a 200 MB, contada durante a leitura | `CourseImporter.copyBounded` |
| **Excesso de entradas** | Máximo de 2.000 entradas no ZIP | `PackageReader` |
| **Entradas duplicadas** (inclusive variando maiúsculas/minúsculas) | Rejeição | `PackageReader` |
| **JSON patológico** (aninhamento profundo que estoura a pilha do parser) | A profundidade é medida **antes** do parse, por varredura linear que ignora colchetes dentro de strings; o limite é 64 | `JsonDepth` |
| **JSON malformado ou com tipos inesperados** | Parser estrito; decodificação para um modelo fechado (campos desconhecidos são erro; discriminadores de tipo de lista fechada) | `PackageFormat.strictJson` |
| **Arquivo disfarçado** (executável chamado `.png`, SVG renomeado) | Só `png`, `jpg`/`jpeg` e `webp`. O conteúdo é conferido pela assinatura do cabeçalho, que precisa corresponder à extensão. Outros tipos são ignorados e não gravados | `ImageHeaders`, `SafePaths.allowedAssetExtensions` |
| **Bomba de pixels** (imagem pequena em bytes que ocupa gigabytes ao decodificar) | As dimensões são lidas do cabeçalho **sem decodificar**: máximo de 8.192 px por lado e 40 megapixels. Na exibição, a imagem é decodificada com subamostragem para a largura da tela, e o cache é limitado a 24 MB | `ImageHeaders`, `ImageLoader` |
| **Gráficos vetoriais maliciosos** | Não há SVG. Os dados de `path` passam por um tokenizador estrito (apenas comandos e números finitos; argumentos completos; até 8.000 caracteres). Coordenadas são limitadas, e o número de elementos também (300) | `PathData`, `PackageValidator` |
| **Conteúdo que esgota a interface** (milhares de cartões, textos gigantes, gráficos com milhões de pontos) | Limites semânticos: módulos, aulas, cartões, opções, itens, nós de hierarquia, pontos por série, tamanhos de texto | `PackageValidator.ContentLimits` |
| **Ids que viram caminhos** (`id` do curso usado em nomes de diretório) | O padrão do id do curso (`[a-z0-9][a-z0-9._-]{2,79}`) é validado no pacote e revalidado (`requireSafeId`) antes de compor qualquer caminho | `PackageValidator`, `CourseFiles` |
| **Importação parcial** (falha no meio deixa o curso corrompido) | Tudo é lido e validado numa área temporária. Só depois de um sucesso completo os assets são trocados e o banco é alterado, **numa transação**. A área temporária é apagada em qualquer caso | `CourseImporter` |
| **Backup malicioso** | Mesmo tratamento: caminhos validados, limites de tamanho (64 MB de dados, 200 MB por pacote, 500 entradas), profundidade de JSON limitada, e versão do backup conferida. Os pacotes dentro do backup são **reimportados pelo mesmo pipeline**, sem ser copiados às cegas | `BackupManager` |
| **Injeção de SQL pela busca** | Consultas parametrizadas do Room. O termo de busca é passado como parâmetro | `ContentDao.searchCards` |

Todas as mensagens de erro são em português, apontam o local do problema e não exibem
conteúdo binário. Textos do pacote mostrados nas mensagens são truncados.

## Testes de segurança

`coursepackage/src/test/.../PackageReaderTest.kt` constrói pacotes hostis e verifica a
rejeição:

- `../` e caminhos absolutos ou com barra invertida;
- bomba de descompressão;
- imagem falsa (texto com extensão `.png`) e tipos não permitidos;
- dimensões excessivas;
- entradas duplicadas;
- arquivo corrompido ou aleatório;
- JSON com 500 níveis de aninhamento;
- campos e tipos desconhecidos;
- versão de formato mais nova;
- referências quebradas.

Também verifica que nada é gravado fora do diretório de destino.

## Fora do escopo

- **Veracidade do conteúdo.** Um pacote válido pode conter erros, desinformação ou
  referências inventadas. O aplicativo declara isso na página de cada curso e no guia
  de autoria. Não há como validar conteúdo sem um especialista ou uma fonte de
  verdade.
- **Direitos autorais** de textos e imagens incluídos nos pacotes: responsabilidade de
  quem produz e de quem importa.
- **Decodificadores de imagem da plataforma.** A decodificação final usa o
  `BitmapFactory` do Android. Os limites acima reduzem o risco, mas uma falha no
  decodificador do sistema só é corrigida por atualização do sistema.
- **Criptografia dos dados locais.** Os dados ficam no armazenamento privado do
  aplicativo, protegido pelo sandbox do Android e pela criptografia do aparelho. O
  arquivo de backup **não é criptografado**: guarde-o com o mesmo cuidado de qualquer
  documento pessoal.
- **Dispositivos com root** ou adulterados.

## Relatar um problema

Abra uma issue no repositório descrevendo o pacote ou o comportamento. Para problemas
que permitam escrever fora do diretório do aplicativo ou travar a importação, não
anexe o pacote publicamente: descreva-o e combine o envio por outro meio.
