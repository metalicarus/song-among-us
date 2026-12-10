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

## Próximo passo

Antes de qualquer tela, um protótipo valida se, com a permissão `drive.file`, um integrante enxerga os áudios que os outros enviaram para a pasta da banda. Os detalhes estão em "Perguntas em aberto", na especificação.
