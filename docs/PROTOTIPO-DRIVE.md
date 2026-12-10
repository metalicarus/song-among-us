# Protótipo: acesso ao Google Drive com `drive.file`

O módulo `prototipo-drive/` responde à pergunta de maior risco técnico da [especificação](ESPECIFICACAO.md#perguntas-em-aberto): com a permissão restrita `drive.file`, o app de um integrante enxerga os áudios que **outras contas** enviaram para a pasta da banda?

É um app Android de uma tela, em Java com layout XML, que conversa direto com a API REST do Drive v3. Não usa nenhuma biblioteca além do login do Google (`play-services-auth`), do AppCompat e do Material.

## O que o protótipo faz

| Botão | O que acontece no Drive |
| --- | --- |
| Conectar conta Google | Pede a permissão `drive.file` e mostra o e-mail da conta. |
| Trocar conta | Abre o seletor de contas Google do Android. A conta escolhida passa a ser usada em todos os botões (e fica salva), o que permite fazer o teste com as duas contas no mesmo celular. |
| Criar pasta de teste | Cria `Song Among Us - teste <data>/` com a subpasta `ideias/`, compartilha a pasta como "qualquer pessoa com o link pode editar" e envia uma ideia (um `.wav` de 2 s e um `.json` com os dados). Preenche o ID da pasta. |
| Confirmar a pasta no seletor do Google | Abre a página [`docs/seletor/`](seletor/index.html) numa aba do Chrome por cima do app. A página mostra o Google Picker com a pasta do convite; ao selecionar, o Google dá ao app acesso `drive.file` àquela pasta e a página volta para o app com o ID. |
| Listar e baixar os arquivos | Lê os dados da pasta, lista o conteúdo, lista `ideias/` e tenta baixar cada arquivo. O resumo separa o que é de outras contas. |
| Enviar áudio de teste | Envia uma nova ideia para `ideias/`. Se não achar a subpasta, tenta enviar direto na pasta da banda. |
| Mandar o ID da pasta | Abre o menu Compartilhar do Android com o ID, como o convite faria. |

Cada passo aparece no resultado com ✔ ou ✘, e nas falhas com o código HTTP e a mensagem do Google. **Copiar resultado** leva tudo para a área de transferência.

O áudio de teste é gerado pelo próprio app (um tom simples), para o protótipo não precisar de permissão de microfone.

## Antes de rodar: configurar o Google Cloud

Feito uma vez, por quem administra o projeto no Google Cloud.

1. Criar (ou escolher) um projeto em https://console.cloud.google.com.
2. Ativar a **Google Drive API** em APIs e serviços → Biblioteca.
3. Configurar a **tela de consentimento OAuth**:
   - tipo de usuário **Externo**, em modo **Teste**;
   - incluir o escopo `.../auth/drive.file`;
   - cadastrar como **usuários de teste** as duas contas Google que vão participar.
4. Criar uma credencial **ID do cliente OAuth** do tipo **Android**:
   - nome do pacote: `com.songamongus.prototipo`;
   - impressão digital SHA-1 do certificado de debug, que sai de:
     ```bash
     ./gradlew :prototipo-drive:signingReport
     ```
     (procure a linha `SHA1` da variante `debug`).

Não há arquivo de configuração para baixar: no Android, o Google reconhece o app pelo nome do pacote e pelo SHA-1. Se aparecer erro de autorização com código 10 (`DEVELOPER_ERROR`), quase sempre é o SHA-1 ou o nome do pacote diferente do cadastrado.

## Roteiro do teste

São duas contas Google: **A** (cria a banda) e **B** (integrante). As duas precisam estar cadastradas como usuários de teste. Pode ser em dois celulares, um com cada conta, ou num celular só com as duas contas adicionadas em Configurações → Contas, alternando pelo botão **Trocar conta**.

1. Com a conta **A**, toque em **Criar pasta de teste**. Todos os passos devem sair com ✔.
2. Leve o ID da pasta para a conta **B**: em outro celular, por **Mandar o ID da pasta**; no mesmo celular, o ID já fica no campo.
3. Com a conta **B** (no mesmo celular, toque em **Trocar conta** e escolha B), toque em **Listar e baixar os arquivos**. *(teste principal)*
4. Ainda com **B**, toque em **Enviar áudio de teste**.
5. Volte para a conta **A** e toque em **Listar e baixar os arquivos**. *(o caminho contrário)*

Guarde o resultado copiado dos passos 3, 4 e 5.

## Como ler o resultado

| O que aconteceu | O que significa |
| --- | --- |
| No passo 3, B lista e baixa os arquivos de A | O desenho da especificação funciona como está, sem o seletor do Google. |
| No passo 3, B recebe 404 ao ler ou listar a pasta | `drive.file` não dá acesso à pasta só pelo ID. É preciso o passo de "confirmar a pasta no seletor do Google", previsto na especificação. |
| B lista, mas a lista vem vazia ou só com os próprios arquivos | O acesso é por arquivo: B só vê o que o app criou com a conta dele. |
| No passo 4, B não consegue enviar | B não tem acesso de escrita à pasta pelo app, mesmo com o compartilhamento. |
| No passo 5, A não vê o que B enviou | O mesmo limite vale para quem criou a banda. A sincronização não funcionaria nos dois sentidos. |

## O seletor do Google

O Google Picker, que é o seletor que concede `drive.file` a uma pasta escolhida, só existe como biblioteca JavaScript para a web, sem versão nativa para Android. Por isso ele fica numa página web, [`docs/seletor/index.html`](seletor/index.html), publicada pelo GitHub Pages em `https://metalicarus.github.io/song-among-us/seletor/`. O app continua em Java; a regra do projeto é não usar Kotlin, e JavaScript em páginas web é permitido.

Como funciona:

1. O app abre a página numa **aba do Chrome por cima do app** (Custom Tabs), com o ID da pasta e a conta depois do `#`, que o navegador não envia ao servidor.
2. A página pede o login pelo Google Identity Services, com a permissão `drive.file`, e abre o Picker mostrando só a pasta do convite.
3. Ao tocar em **Selecionar**, o Google registra que o app pode acessar aquela pasta. O acesso vale para o projeto do Google Cloud inteiro (`setAppId` com o número do projeto), então o cliente Android também ganha o acesso.
4. A página volta para o app com `songamongus-prototipo://pasta-escolhida?id=<ID>`, e o app preenche o campo da pasta.

Não foi usada uma WebView (o navegador embutido que apps como o Instagram usam), porque o Google bloqueia o login em WebViews. A aba do Chrome tem a mesma aparência de "navegador dentro do app" e é o caminho que o Google recomenda.

### Configuração do seletor

Feita uma vez, no mesmo projeto do Google Cloud:

1. Ativar a **Google Picker API** em APIs e serviços → Biblioteca.
2. Criar uma **chave de API** em APIs e serviços → Credenciais, com duas restrições:
   - restrição de aplicativo: **referenciadores HTTP**, com `https://metalicarus.github.io/*`;
   - restrição de API: só a **Google Picker API**.
3. Criar um **ID do cliente OAuth** do tipo **Aplicativo da Web**, com a origem JavaScript autorizada `https://metalicarus.github.io`.
4. Anotar o **número do projeto**, que aparece no painel do projeto (não é o ID do projeto).
5. Preencher o `CONFIG` no topo do script de `docs/seletor/index.html` com o ID do cliente Web, a chave de API e o número do projeto. Esses três valores são públicos por natureza; a proteção está nas restrições dos passos 2 e 3.
6. No GitHub, em **Settings → Pages**, publicar a branch `main` com a pasta `/docs`. A página fica em `https://metalicarus.github.io/song-among-us/seletor/`.

### Teste com o seletor

1. Com a conta **B**, toque em **Confirmar a pasta no seletor do Google**, entre com a conta B se o Google pedir e selecione a pasta.
2. De volta ao app, ainda com **B**, toque em **Listar e baixar os arquivos**. A pergunta principal: B passa a ver a pasta e os arquivos que A enviou?
3. Com **B**, toque em **Enviar áudio de teste**.
4. Com a conta **A**, toque em **Confirmar a pasta no seletor do Google** também e depois em **Listar e baixar os arquivos**. A vê o que B enviou?

Se B passar a ver a pasta, mas não os arquivos de dentro dela, a seleção da pasta não se estende ao conteúdo. Nesse caso, o caminho que sobra é a permissão restrita (`drive.readonly` ou `drive`), que exige verificação do app pelo Google para publicar.

## Resultado do teste (10 de dezembro de 2026)

Feito num Galaxy S22 Ultra (Android 16), com duas contas Google no mesmo aparelho, alternando pelo botão **Trocar conta**. A conta A criou a pasta; a conta B recebeu só o ID.

| Passo | Resultado |
| --- | --- |
| 1. A cria a pasta, a subpasta `ideias/`, o compartilhamento por link e uma ideia | ✔ Tudo funcionou. |
| 3. B lê e lista a pasta pelo ID | ✘ Ler a pasta: **HTTP 404**, "File not found". Listar: **0 itens**. |
| 4. B envia um áudio para a pasta | ✔ O envio foi aceito. Como B não enxerga `ideias/`, o arquivo foi para a raiz da pasta. |
| 5. A lista a pasta de novo | A vê só os próprios arquivos. **Os arquivos enviados por B não aparecem.** |

**Conclusão: com `drive.file`, cada conta enxerga só os arquivos que o app criou com ela mesma.** O compartilhamento "qualquer pessoa com o link pode editar" não muda isso: ele dá acesso à pessoa, não ao app. Nem o integrante vê o que a banda enviou, nem quem criou a banda vê o que o integrante enviou. O desenho da especificação, sem o seletor do Google, não funciona em nenhum dos dois sentidos.

Uma assimetria curiosa: B conseguiu **gravar** na pasta sem conseguir **ler** nada dela. Isso não resolve o problema, porque ninguém mais enxergaria o que B gravou pelo app.

Decisão seguinte: manter o Drive (o armazenamento fica na cota de cada usuário) e testar o Google Picker numa página web, descrito em "O seletor do Google", acima.
