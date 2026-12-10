# App de ideias para bandas — funcionalidades e fluxos

10 de dezembro de 2026 · Mateus Silva

> Para quem for desenvolver: os wireframes das telas estão na pasta `wireframes/`, em PNG (para ver) e em HTML (para abrir no navegador e clicar entre as telas), nas versões clara e escura. O nome do app ainda não foi definido; onde aparece `[Nome do app]`, `[Nome da banda]` ou `[CÓDIGO]`, é texto provisório.

## Visão e problema

O app é um acervo compartilhado de ideias musicais da banda: riffs, bases e trechos gravados no celular ficam numa pasta do Google Drive da própria banda, e cada integrante ouve, organiza e envia novas ideias pelo app no Android.

Hoje os integrantes mandam essas gravações por áudio no WhatsApp. Elas se perdem no histórico da conversa, e recuperá-las depende de rolar mensagens antigas ou de alguém salvar manualmente no Drive.

A v1 resolve três coisas: nenhuma ideia se perde, todo mundo vê o mesmo acervo, e mandar uma ideia nova é tão rápido quanto mandar um áudio no WhatsApp.

## Decisões já tomadas

- **Só Android.** Não há versão para iPhone ou Mac na v1. O público-alvo inicial são bandas independentes no Brasil, onde o Android domina.
- **Java nativo, com layouts em XML.** O app é escrito em Java, não em Kotlin, e as telas usam layouts XML, já que o Jetpack Compose só funciona com Kotlin. As bibliotecas centrais têm uso em Java: WorkManager para a checagem em segundo plano, Media3 para tocar e gravar áudio, login Google e a API do Google Drive. Exemplos da documentação que vierem em Kotlin devem ser convertidos para Java.
- **O Google Drive é o banco de dados.** Não existe servidor próprio: os áudios e os metadados ficam numa pasta do Drive de quem criou a banda. A banda não paga assinatura nem depende do app continuar no ar para ter seus arquivos.
- **Todo mundo entra com a conta Google.** Ler a pasta só com o link é possível, mas enviar, editar e apagar arquivos pela API exige login. Como todo Android já tem uma conta Google, o login é um toque.
- **Permissão restrita.** O app pede apenas o acesso `drive.file`, que só alcança arquivos e pastas que o próprio app criou ou que a pessoa escolheu. O app nunca enxerga o resto do Drive.
- **Dois papéis na entrada.** "Sou uma banda" cria a pasta; "Faço parte de uma banda" entra numa pasta que já existe.
- **Funciona offline, como o Anki.** Cada celular guarda uma cópia local do acervo e sincroniza com o Drive quando há conexão.
- **O desenvolvimento começa por um protótipo do acesso ao Drive.** Antes de qualquer tela, um protótipo mínimo confirma se o acesso restrito deixa um integrante ver os áudios que os outros enviaram (ver Perguntas em aberto). A resposta pode mudar a arquitetura.

## Funcionalidades da v1

A v1 tem nove funcionalidades essenciais e quatro desejáveis. As essenciais cobrem o ciclo completo: criar a banda, convidar, enviar uma ideia e ouvir o acervo.

| Funcionalidade | O que faz | Prioridade |
| --- | --- | --- |
| Criar banda | Faz login, cria a pasta da banda no Drive e deixa ela editável para quem tem o link. | Essencial |
| Convidar integrantes | Gera um link de convite para mandar pelo WhatsApp. Quem toca no link cai direto na tela de entrar na banda. | Essencial |
| Entrar na banda | Recebe o link de convite (ou o código colado), faz login e confirma a pasta no seletor do Google uma única vez. | Essencial |
| Acervo | Lista as ideias da banda, mais recentes primeiro, com título, autor, instrumento, duração e data. | Essencial |
| Player | Toca, pausa, avança e repete um trecho em loop. | Essencial |
| Gravar ideia | Grava direto no app com um toque e abre o formulário de envio. | Essencial |
| Receber do WhatsApp | O app aparece no menu Compartilhar do Android. Um áudio do WhatsApp vira uma ideia da banda em dois toques. | Essencial |
| Organizar por música | Agrupa ideias numa música em construção ("Música nova 3", "Balada do Zé"). | Essencial |
| Sincronização offline | Guarda o acervo no celular e sincroniza com o Drive quando há conexão. | Essencial |
| Novidades | Marca as ideias que você ainda não ouviu e mostra quem enviou o quê. | Desejável |
| Comentários | Comentário de texto em cada ideia, opcionalmente preso a um ponto do áudio. | Desejável |
| Busca e filtros | Busca por título e filtra por autor, instrumento, música e tag. | Desejável |
| Aviso de ideia nova | Notificação no celular quando alguém envia uma ideia, a partir de uma checagem periódica do Drive. | Desejável |

## Fluxos principais

Os dois caminhos de entrada levam ao mesmo acervo. Telas correspondentes nos wireframes entre parênteses.

**Criar a banda ("Sou uma banda")**

1. Abrir o app pela primeira vez e escolher "Sou uma banda" (01-boas-vindas).
2. Entrar com a conta Google.
3. Dar nome à banda (02-criar-banda).
4. O app cria a pasta no Drive.
5. Mandar o convite pelo WhatsApp (03-banda-criada).
6. Ir para o acervo (05-acervo).

**Entrar numa banda ("Faço parte de uma banda")**

1. Abrir o app e escolher "Faço parte de uma banda", ou tocar direto no link de convite (01-boas-vindas).
2. Colar o código, se não veio pelo link (04-entrar-na-banda).
3. Entrar com a conta Google.
4. Confirmar a pasta no seletor do Google.
5. Ir para o acervo (05-acervo).

**Enviar uma ideia**

1. Começa de um de dois jeitos:
    - gravar no app, pelo botão "Gravar ideia" do acervo (07-gravar); ou
    - fora do app, compartilhar um áudio do WhatsApp pelo menu Compartilhar do Android.
2. Preencher título, música e instrumento (08-nova-ideia).
3. O app salva no celular e envia ao Drive.
4. Todos recebem na próxima sincronização, e a ideia aparece no acervo de todo mundo.

**Ouvir uma ideia**

1. Tocar numa ideia do acervo (05-acervo).
2. Ouvir, repetir um trecho em loop e comentar num ponto do áudio (06-ideia).

## Integração com o Google Drive

Cada banda é uma pasta no Drive de quem a criou. Os dados ficam em dois níveis: um arquivo individual por ideia, que é a fonte da verdade, e um arquivo geral, que é um índice para o app carregar o acervo rápido.

Estrutura da pasta:

```
Nome da Banda/
  banda.json            configurações da banda: nome, criador, versão do formato
  acervo.json           arquivo geral: índice de todas as ideias
  integrantes/
    <conta>.json        um por integrante: nome, instrumento, ideias já ouvidas
  ideias/
    <id>.m4a            o áudio (.m4a, .opus do WhatsApp, .mp3)
    <id>.json           arquivo individual: título, autor, música, instrumento, data
  comentarios/
    <id>-<n>.json       um arquivo por comentário
```

**Arquivos individuais.** Cada ideia tem o áudio e um `.json` pequeno com os dados dela, com o mesmo identificador no nome. Só quem envia uma ideia escreve o `.json` dela, então duas pessoas enviando ao mesmo tempo nunca disputam o mesmo arquivo.

**Arquivo geral.** O `acervo.json` lista todas as ideias com os dados de cada uma, para o app montar a tela do acervo com uma única leitura em vez de abrir dezenas de arquivos. Ele é um resumo dos arquivos individuais, nunca a única cópia de nada.

**Arquivos de integrante.** Ao entrar na banda, o app cria o arquivo da pessoa em `integrantes/`, e só o celular dela escreve nele: o perfil e a lista de ideias que ela já ouviu. É essa lista que alimenta as marcas de "não ouvida" e os avisos de ideia nova. A lista de integrantes da banda é a própria lista de arquivos dessa pasta, então ninguém edita um arquivo compartilhado para entrar. O `banda.json` guarda só configurações que mudam pouco, e só quem criou a banda o edita.

**Regras para os arquivos conviverem:**

1. Ao enviar uma ideia, o app grava o áudio e o `.json` individual primeiro, e só depois atualiza o `acervo.json`.
2. Para atualizar o `acervo.json`, o app relê a versão atual no Drive, acrescenta a ideia e grava. O Drive informa a versão de cada arquivo; se outra pessoa gravou no meio do caminho, o app relê e tenta de novo.
3. Na sincronização, o app compara o `acervo.json` com a lista de arquivos da pasta `ideias/`. Uma ideia que está na pasta e falta no índice entra no índice; uma que sumiu da pasta sai dele.
4. Se o `acervo.json` estiver corrompido ou for apagado, qualquer celular o reconstrói a partir dos arquivos individuais.

Como o acesso funciona:

1. Quem cria a banda faz login e o app cria a pasta com o acesso `drive.file`. A pasta é compartilhada como "qualquer pessoa com o link pode editar".
2. O convite leva o identificador da pasta. Quem entra faz login com a própria conta Google.
3. Na primeira vez, o integrante confirma a pasta no seletor do Google. É esse passo que dá ao app permissão sobre aquela pasta e nada mais.
4. Dali em diante, ler, enviar e apagar ideias acontece direto entre o celular e o Drive.

Um arquivo de áudio que alguém do grupo apaga some para todos, porque todos têm permissão de edição. A v1 manda o arquivo para a lixeira do Drive em vez de apagar de vez, para dar 30 dias de margem a um erro.

O convite precisa de um link que o Android abra no app. Um link da pasta do Drive abre o navegador, não o app, então o convite usa um link próprio do app (com domínio próprio) ou um código curto para colar.

## Fora da v1

- Versões para iPhone, Mac e web.
- Gravação multipista e sobreposição de uma ideia sobre outra.
- Mudar tom e velocidade do áudio, separar instrumentos (stems).
- Letras, cifras e partituras junto das ideias.
- Setlist, agenda de ensaios e shows.
- Servidor próprio para notificações instantâneas. Na v1 o aviso de ideia nova vem de uma checagem periódica do Drive, então pode chegar com alguns minutos de atraso.

## Perguntas em aberto

- [x] **Validar o acesso restrito com uma pasta compartilhada.** Testado em 10/12/2026 com o protótipo (`prototipo-drive/`): com `drive.file` e sem o seletor do Google, cada conta enxerga só os arquivos que o app criou com ela mesma, nos dois sentidos. O seletor do Google só existe em JavaScript, o que o projeto não usa. Detalhes em [PROTOTIPO-DRIVE.md](PROTOTIPO-DRIVE.md#resultado-do-teste-10-de-dezembro-de-2026).
- [ ] **Escolher o acesso ao Drive.** Consequência do teste acima. O armazenamento continua no Drive, na cota de cada usuário: servidor ou banco próprio estão descartados. Em teste: o seletor do Google (Google Picker) numa página web aberta dentro do app, que mantém o `drive.file` (ver [PROTOTIPO-DRIVE.md](PROTOTIPO-DRIVE.md#o-seletor-do-google)). Se ele não der acesso ao conteúdo da pasta, sobra a permissão restrita (`drive.readonly` ou `drive`), que exige verificação do app pelo Google para publicar.
- [ ] **Nome do app.** Candidato atual: "Song Among Us". Verificar marcas parecidas na Play Store, no INPI e na base de marcas da OMPI.
- [ ] **Uma pessoa em várias bandas.** Muitos músicos tocam em mais de uma banda. Decidir se a v1 já permite trocar de banda dentro do app.
- [ ] **Quem pode apagar.** Todos editam a pasta, então todos podem apagar qualquer ideia. Decidir se o app limita apagar ao autor da ideia.
- [ ] **Link de convite.** Domínio próprio para o link abrir o app, ou só um código curto na v1.

## Wireframes

| Tela | Arquivo |
| --- | --- |
| Boas-vindas | `01-boas-vindas` |
| Criar banda | `02-criar-banda` |
| Banda criada (convite) | `03-banda-criada` |
| Entrar na banda | `04-entrar-na-banda` |
| Acervo | `05-acervo` |
| Ouvir uma ideia | `06-ideia` |
| Gravar | `07-gravar` |
| Nova ideia (formulário de envio) | `08-nova-ideia` |

Cada tela existe em `wireframes/claro/` e `wireframes/escuro/`, como `.png` e `.html`. Paleta usada:

| Uso | Claro | Escuro |
| --- | --- | --- |
| Fundo | `#ffffff` | `#121212` |
| Superfície (cartões, campos preenchidos) | `#f4f4f2` | `#232321` |
| Texto | `#1c1c1a` | `#ececea` |
| Texto secundário | `#5f5f5a` | `#a3a39d` |
| Bordas | `#d6d6d2` | `#3a3a36` |
| Botão principal (fundo / texto) | `#1c1c1a` / `#ffffff` | `#ececea` / `#121212` |
| Destaque: gravar, ideia não ouvida | `#c2410c` | `#fb923c` |

Fonte: Inter. Cantos de 12 px em campos e botões, 16 px em cartões. Áreas de toque com pelo menos 44 px.
