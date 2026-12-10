# Protótipo: acesso ao Google Drive com `drive.file`

O módulo `prototipo-drive/` responde à pergunta de maior risco técnico da [especificação](ESPECIFICACAO.md#perguntas-em-aberto): com a permissão restrita `drive.file`, o app de um integrante enxerga os áudios que **outras contas** enviaram para a pasta da banda?

É um app Android de uma tela, em Java com layout XML, que conversa direto com a API REST do Drive v3. Não usa nenhuma biblioteca além do login do Google (`play-services-auth`), do AppCompat e do Material.

## O que o protótipo faz

| Botão | O que acontece no Drive |
| --- | --- |
| Conectar conta Google | Pede a permissão `drive.file` e mostra o e-mail da conta. |
| Criar pasta de teste | Cria `Song Among Us - teste <data>/` com a subpasta `ideias/`, compartilha a pasta como "qualquer pessoa com o link pode editar" e envia uma ideia (um `.wav` de 2 s e um `.json` com os dados). Preenche o ID da pasta. |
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

São duas contas Google: **A** (cria a banda) e **B** (integrante). O ideal é usar dois celulares ou dois emuladores, um com cada conta. Com um aparelho só, dá para cadastrar as duas contas nele e escolher a conta na tela do Google; para trocar depois, remova o acesso do app em https://myaccount.google.com/connections.

1. **A** toca em **Criar pasta de teste**. Todos os passos devem sair com ✔.
2. **A** toca em **Mandar o ID da pasta** e envia para **B**.
3. **B** cola o ID e toca em **Listar e baixar os arquivos**. *(teste principal)*
4. **B** toca em **Enviar áudio de teste**.
5. **A** toca em **Listar e baixar os arquivos**. *(o caminho contrário)*

Guarde o resultado copiado dos passos 3, 4 e 5.

## Como ler o resultado

| O que aconteceu | O que significa |
| --- | --- |
| No passo 3, B lista e baixa os arquivos de A | O desenho da especificação funciona como está, sem o seletor do Google. |
| No passo 3, B recebe 404 ao ler ou listar a pasta | `drive.file` não dá acesso à pasta só pelo ID. É preciso o passo de "confirmar a pasta no seletor do Google", previsto na especificação. |
| B lista, mas a lista vem vazia ou só com os próprios arquivos | O acesso é por arquivo: B só vê o que o app criou com a conta dele. |
| No passo 4, B não consegue enviar | B não tem acesso de escrita à pasta pelo app, mesmo com o compartilhamento. |
| No passo 5, A não vê o que B enviou | O mesmo limite vale para quem criou a banda. A sincronização não funcionaria nos dois sentidos. |

## Limite conhecido: o seletor do Google

O protótipo **ainda não tem** o passo "confirmar a pasta no seletor do Google". Até onde se sabe, o Google Picker, que é o seletor que concede `drive.file` a uma pasta escolhida, só existe como biblioteca JavaScript para a web, e não há versão nativa para Android. O seletor de arquivos do próprio Android não dá ao app acesso pela API do Drive.

Por isso o protótipo testa primeiro o caminho sem seletor. O projeto é só Java, sem Kotlin e sem outras linguagens, então abrir o Google Picker numa página em JavaScript está descartado. Se o passo 3 falhar, as saídas são:

- pedir uma permissão mais ampla (`drive.readonly` ou `drive`). O Google trata essas permissões como restritas e exige uma verificação do app antes da publicação;
- mudar o desenho do armazenamento.

A escolha entre elas é uma decisão do projeto, que depende do resultado deste teste.
