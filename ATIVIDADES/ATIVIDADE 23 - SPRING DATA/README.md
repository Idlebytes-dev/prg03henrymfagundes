# Atividade 23 — Spring Data JPA

O Spring Data gera os repositórios de usuários e perfis. Os serviços recebem interfaces pequenas. O Flyway aplica as migrations antes da validação do Hibernate.

O cadastro e a alteração de login usam a consulta derivada `existsByLogin`. A busca da listagem usa JPQL com duas condições (nome ou login), ignora maiúsculas e ordena pelo ID. Os 69 testes anteriores foram preservados. Os DAOs antigos ficaram em fontes de teste para viabilizar a execução dos testes que os instanciam. A suíte agora soma 72 testes com PostgreSQL.

## Estatística do commit de implementação

```text
 pom.xml                                            |   7 +-
 src/main/java/br/com/ifba/infra/BancoDados.java    |  75 ---------------
 .../java/br/com/ifba/infra/ConfiguracaoJpa.java    |  21 -----
 .../java/br/com/ifba/infrastructure/JPAUtil.java   |  31 -------
 .../java/br/com/ifba/usuario/dao/PerfilIDao.java   |  10 +-
 .../java/br/com/ifba/usuario/dao/UsuarioIDao.java  |  13 ++-
 .../ifba/usuario/repository/PerfilRepository.java  |  18 ++++
 .../ifba/usuario/repository/UsuarioRepository.java |  31 +++++++
 .../com/ifba/usuario/service/UsuarioService.java   |  12 +--
 src/test/java/br/com/ifba/infra/BancoDados.java    |  43 +++++++++
 .../br/com/ifba/infrastructure/dao/GenericDao.java |   5 -
 .../com/ifba/infrastructure/dao/GenericIDao.java   |   0
 .../java/br/com/ifba/usuario/dao/PerfilDao.java    |   8 --
 .../java/br/com/ifba/usuario/dao/UsuarioDao.java   |   8 --
 .../usuario/repository/SpringDataRepositoryIT.java | 103 +++++++++++++++++++++
 15 files changed, 226 insertions(+), 159 deletions(-)
```

O commit removeu 159 linhas.

[Suíte verde](testes.png) · [Login](login.png)
