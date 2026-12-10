# Song Among Us

App Android para guardar as ideias musicais de uma banda num lugar só. Riffs, bases e trechos gravados no celular ficam numa pasta do Google Drive da própria banda, e cada integrante ouve, organiza e envia novas ideias pelo app.

O nome é provisório.

## Documentação

- [Especificação](docs/ESPECIFICACAO.md): visão, decisões já tomadas, funcionalidades da v1, fluxos, integração com o Google Drive e perguntas em aberto.
- [Wireframes](docs/wireframes/): as 8 telas da v1 em PNG e HTML navegável, nos temas [claro](docs/wireframes/claro/) e [escuro](docs/wireframes/escuro/).

## Stack

- Android, em Java, com layouts em XML.
- Google Drive como armazenamento, com a permissão `drive.file`. Não há servidor próprio.
- WorkManager para a sincronização em segundo plano e Media3 para tocar áudio.

## Estrutura

| Pasta | O que tem |
| --- | --- |
| `prototipo-drive/` | Protótipo do acesso ao Google Drive. Roteiro de teste em [docs/PROTOTIPO-DRIVE.md](docs/PROTOTIPO-DRIVE.md). |
| `docs/` | Especificação, wireframes e roteiros. |

O projeto é só Java: os scripts de build usam Groovy (`build.gradle`), não Kotlin DSL.

## Compilar

Precisa do JDK 17 ou mais novo e do Android SDK (com `sdk.dir` no `local.properties`, que não vai para o git).

```bash
./gradlew :prototipo-drive:assembleDebug
```

O APK sai em `prototipo-drive/build/outputs/apk/debug/`. Para instalar num celular conectado por USB:

```bash
./gradlew :prototipo-drive:installDebug
```

## Próximo passo

Rodar o protótipo com duas contas Google e registrar o resultado. É ele que confirma se o desenho de acesso ao Drive da especificação funciona.
