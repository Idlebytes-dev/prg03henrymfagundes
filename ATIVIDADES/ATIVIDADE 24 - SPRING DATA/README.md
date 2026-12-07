# Atividade 24 — Lombok e log

O Maven executa o processador de anotações do Lombok no JDK 25. As entidades usam anotações nos campos e os serviços e controllers recebem suas dependências por construtores gerados. A igualdade de usuário continua definida pelo login, incluindo o caso em que ambas as instâncias possuem login nulo. Perfil conserva a igualdade por identidade. A representação textual omite credenciais e dados pessoais. O setter de ID permaneceu temporariamente para preservar os testes desta atividade.

O Logback grava eventos em `logs/app.log`. Os eventos de cadastro usam o ID e a autenticação registra apenas o resultado. A configuração padrão desliga a impressão de SQL.

## Estatística da implementação

```text
 pom.xml                                            |  16 +++
 .../java/br/com/ifba/ApexOptimaApplication.java    |   6 +-
 .../infrastructure/entity/PersistenceEntity.java   |   6 +-
 .../infrastructure/view/TarefaDaInterface.java     |   5 +
 .../br/com/ifba/sessao/demo/SessionStateDemo.java  |  11 +-
 .../ifba/usuario/controller/PerfilController.java  |   9 +-
 .../ifba/usuario/controller/UsuarioController.java |   9 +-
 .../java/br/com/ifba/usuario/entity/Perfil.java    |  36 ++----
 .../java/br/com/ifba/usuario/entity/Usuario.java   | 122 ++++++---------------
 .../br/com/ifba/usuario/service/PerfilService.java |   9 +-
 .../com/ifba/usuario/service/UsuarioService.java   |  20 ++--
 src/main/resources/application.properties          |   5 +-
 12 files changed, 104 insertions(+), 150 deletions(-)
```

Foram removidas 150 linhas no commit de implementação. Os 72 testes passaram sem mudanças em src/test.

[Diferença das entidades](diff.png) · [Testes](testes.png) · [Login](login.png) · [Console](log.png)
