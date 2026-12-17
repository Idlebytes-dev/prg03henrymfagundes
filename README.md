# ApexOptima — Real-Time Motorsport Strategy & Telemetry Engine

Projeto desenvolvido para as disciplinas de **Programação Orientada a Objetos** (3º Semestre) e **Programação Web** (4º Semestre).

---

## Simulador de Estratégia e Telemetria F1 (MVP Pit-Wall)

O **ApexOptima** inclui um simulador determinístico de corrida seca de Fórmula 1 com **20 carros**, motor matemático em Java SE 25 puro, persistência relacional em PostgreSQL (**9 entidades JPA e 11 relacionamentos mapeados** via Spring Data JPA + Flyway `V1`–`V5`) e interface Swing escura inspirada em softwares profissionais de pit-wall. Todas as recomendações são calculadas em tempo real a partir das regras de negócio do [SRS](ATIVIDADES/ATIVIDADE%2001%20-%20DOCUMENTO%20REQUISITOS/SRS.md) / [DER](ATIVIDADES/ATIVIDADE%2001%20-%20DOCUMENTO%20REQUISITOS/DER.md), sem resultados fixos em código.

- **Diagrama de Classes e Mapa das 11 Relações JPA:** [DIAGRAMA_CLASSES.md](DIAGRAMA_CLASSES.md)
- **Roteiro de Apresentação e Guia de Arguição (PT-BR):** [APRESENTACAO.md](APRESENTACAO.md)
- **Auditoria SOLID:** [SOLID.md](SOLID.md)

### Como iniciar a aplicação

Requisito: **JDK 25**.

#### 1. Modo Demonstração Offline (recomendado para apresentação — sem banco, login ou internet)

Usa exatamente o mesmo motor e a mesma interface Swing do sistema completo:

```bash
# Abre a tela "Nova Simulação" em modo offline
./mvnw compile exec:java -Dexec.mainClass=br.com.ifba.simulacao.ApexOptimaDemoLauncher

# Opcional: abrir diretamente no cockpit pit-wall do cenário principal (Interlagos SC)
./mvnw compile exec:java -Dexec.mainClass=br.com.ifba.simulacao.ApexOptimaDemoLauncher \
  -Dexec.args="--pitwall --cenario=interlagos-sc-referencia"

# Execução direta após ./mvnw compile (sem Spring/JPA no classpath)
java -cp target/classes br.com.ifba.simulacao.ApexOptimaDemoLauncher
```

#### 2. Modo Completo com Spring Boot, Login, CRUD e PostgreSQL

```bash
# Abre a tela de login; após autenticar, abre "Nova Simulação" com acesso direto à Gestão de Usuários e Perfis
./mvnw spring-boot:run

# Apenas validar migrations Flyway (V1–V5) e schema Hibernate sem abrir a interface
./mvnw spring-boot:run -Dspring-boot.run.arguments=--validar-banco
```

#### 3. Executar suítes de testes

```bash
# Suíte padrão (unitários + regressão matemática + arquitetura + serviços)
./mvnw clean test

# Suíte completa com PostgreSQL isolado (requer APEXOPTIMA_TEST_JDBC_URL, APEXOPTIMA_TEST_DB_USER e APEXOPTIMA_TEST_DB_PASSWORD)
./mvnw -B -Pintegracao clean verify
```

---

### Arquitetura Orientada a Objetos e Padrões Aplicados

O núcleo de simulação permanece **100% Java puro** (verificado automaticamente por `ArchitectureAndUiLifecycleTest`), sem nenhuma importação de `javax.swing.*`, `java.awt.*`, `org.springframework.*`, `jakarta.persistence.*` ou `org.hibernate.*`:

- **GoF State Pattern (`br.com.ifba.sessao.estado` e `Session`)**: `Session` delega a perda no pit lane e os multiplicadores físicos de ritmo, consumo e desgaste para `GreenFlagState`, `VirtualSafetyCarState`, `SafetyCarState` e `RedFlagState`. Construtores sem argumentos preservam os valores legados do DER (`21,5 s / 12,0 s / 12,0 s`) para compatibilidade com as atividades anteriores, enquanto sessões calibradas recebem os valores exatos do circuito selecionado.
- **GoF Strategy Pattern (`br.com.ifba.simulacao.pneu`)**: `TireDegradationStrategy` encapsula a degradação não-linear e o limiar de *cliff* em `SoftCompoundStrategy`, `MediumCompoundStrategy` e `HardCompoundStrategy` (instanciadas via `TireStrategyFactory` sem alocação em hot-path).
- **Immutable Snapshot Pattern (`br.com.ifba.simulacao.modelo`)**: `CarStateSnapshot`, `RaceSnapshot`, `StrategyOption`, `StrategyRecommendation` e `UndercutOvercutAnalysis` isolam completamente o estado da corrida entre o motor e a interface Swing.
- **Concorrência segura na UI (`SimulationWorkerQueue`)**: todos os cálculos de volta, troca de bandeira e otimização executam fora da *Event Dispatch Thread* (EDT), com versionamento monotônico que descarta resultados obsoletos e encerra timers e workers ao fechar a janela.

---

### Modelos Matemáticos Implementados (SRS)

- **Degradação Não-Linear e Cliff (`BR-STR-03`)**:
  $$\Delta T_{deg}(a, C) = \left(\alpha_C \cdot a + \beta_C \cdot a^2 + \Omega_{cliff}(a, C)\right) \cdot k_{desgaste}$$
  - **Macio (Soft)**: offset `-0,400 s/volta`, $\alpha = 0{,}060$, $\beta = 0{,}0040$, $L_{cliff} = 18$ voltas.
  - **Médio (Medium)**: offset `0,000 s/volta`, $\alpha = 0{,}035$, $\beta = 0{,}0018$, $L_{cliff} = 28$ voltas.
  - **Duro (Hard)**: offset `+0,350 s/volta`, $\alpha = 0{,}018$, $\beta = 0{,}0008$, $L_{cliff} = 42$ voltas.
  - **Aquecimento inicial**: `+0,600 s` uma única vez na volta de saída de um jogo novo (`idade == 0`). Os valores são acumulados em `double` antes do arredondamento *half-up* para milissegundos inteiros.
- **Regulamento de Compostos Secos (`BR-SPT-01`)**: exige ao menos 2 compostos secos distintos; estratégias que violam a regra são marcadas como `ILEGAL` e excluídas da recomendação ótima.
- **Perda Dinâmica no Pit Lane (`BR-SPT-02`)**: somente a parada imediata na volta atual recebe o desconto de `VSC`/`SC`; paradas projetadas para voltas posteriores pagam o custo de Bandeira Verde. O tempo padrão de serviço (`2,400 s`) já está incluso na perda total; ajustes manuais somam ou subtraem apenas a diferença em relação ao baseline.
- **Combustível e Parque Fechado (`BR-STR-04` / `BR-SPT-03`)**: alívio de massa de `0,035 s/kg`, consumo escalado por bandeira (`100%` Verde, `65%` VSC, `50%` SC, `0%` Vermelha) e alerta crítico quando a projeção final fica abaixo da reserva mínima FIA de `0,800 kg` (`1,0 L`).
- **Ar Sujo, Tráfego e DRS (`BR-STR-02`)**: para $\Delta t \le 1{,}200\text{ s}$, aplica multiplicador térmico de desgaste até `+30%` e perda aerodinâmica calibrada por circuito; alerta de bloqueio severo de retorno para $\Delta t \le 0{,}800\text{ s}$; DRS ativo em Bandeira Verde para $\Delta t \le 1{,}000\text{ s}$ após a volta 2.
- **Filtro de Ruído de Telemetria (`BR-TEL-01`)**: `TelemetryNoiseFilter` implementa mediana móvel ($N=5$) e validação de envelope físico (`0..420 km/h`).

---

### Calibração de Circuitos, Fontes e Premissas

Os perfis ficam em [circuitos.properties](src/main/resources/br/com/ifba/simulacao/circuitos.properties) e podem ser sobrescritos sem editar código Java via arquivo local `config/circuitos.properties` (ou diretamente na tela *Nova Simulação*).

| Circuito e Temporada | Voltas | Pit Verde (medido — Briefing F1) | Pit VSC (estimativa) | Pit SC (estimativa) | Economia SC vs Verde | Origem dos valores neutralizados |
| :--- | ---: | ---: | ---: | ---: | ---: | :--- |
| [Interlagos 2025](https://www.formula1.com/nl-NL/latest/article/need-to-know-the-most-important-facts-stats-and-trivia-ahead-of-the-2025-sao.4q3WPe5DWYcZPJ3ThYZole) | [71](https://www.formula1.com/en/racing/2025/brazil) | `20,800 s` | `13,416 s` | `11,378 s` | `9,422 s` | Razões agrupadas OpenF1 (`0,645` VSC / `0,547` SC) |
| [Silverstone 2026](https://www.formula1.com/nl-NL/latest/article/need-to-know-the-most-important-facts-stats-and-trivia-ahead-of-the-2026-british-grand-prix.6zB1eKpKSqJjdYtLxye7eG.6zB1eKpKSqJjdYtLxye7eG) | [52](https://www.formula1.com/en/racing/2026/great-britain) | `20,000 s` | `12,900 s` | `10,940 s` | `9,060 s` | Razões agrupadas OpenF1 (`0,645` VSC / `0,547` SC) |
| [Sakhir 2025](https://www.formula1.com/nl-NL/latest/article/need-to-know-the-most-important-facts-stats-and-trivia-ahead-of-the-2025-bahrain-grand-prix.2UBRH78pLhBrYbZoChAvHZ) | [57](https://www.formula1.com/en/racing/2025/bahrain) | `22,900 s` | `14,771 s` | `12,526 s` | `10,374 s` | Razões agrupadas OpenF1 (`0,645` VSC / `0,547` SC) |
| [Suzuka 2026](https://www.formula1.com/nl-NL/latest/article/need-to-know-the-most-important-facts-stats-and-trivia-ahead-of-the-2026-japanese-grand-prix.59xoCL07qjNCWPVzBJOmK2) | [53](https://www.formula1.com/en/racing/2026/japan) | `23,750 s` | `15,319 s` | `11,750 s` | `12,000 s` | VSC agrupado OpenF1; SC sobrescrito pelo [debrief McLaren Japão 2026](https://www.mclaren.com/racing/formula-1/2026/japanese-grand-prix/strategy-debrief/) (~`12 s` economizados) |
| [Marina Bay 2025](https://www.formula1.com/nl-NL/latest/article/need-to-know-the-most-important-facts-stats-and-trivia-ahead-of-the-2025-singapore.468A8YSelm8nsKywLuGTf.468A8YSelm8nsKywLuGTf) | [62](https://www.formula1.com/en/racing/2025/singapore) | `29,100 s` | `18,770 s` | `15,918 s` | `13,182 s` | Razões agrupadas OpenF1 (`0,645` VSC / `0,547` SC) |

- **Fontes medidas vs. estimativas**: as perdas em Bandeira Verde vêm dos briefings oficiais da Fórmula 1; as perdas em VSC e SC usam os multiplicadores medianos do estudo [DataField OpenF1 (Capítulo 14)](https://datafield.dev/formula-one-analytics/part-02/chapter-14/) (`0,645` para VSC e `0,547` para SC) calculados em milissegundos inteiros com arredondamento *half-up*, exceto Suzuka SC (debrief McLaren 2026).
- **Limitações do MVP desktop**: simula exclusivamente corridas em pista seca (sem radar meteorológico ou pneus Intermediário/Chuva), utiliza grid determinístico de 20 carros sem telemetria externa/WebSockets/painel web (previstos para o 4º semestre conforme SRS) e trata VSC/SC como estimativas transparentes sujeitas ao instante real de acionamento e formação da fila.

---

### Roteiro Rápido de Apresentação (5 minutos — Português)

1. **Abertura Offline (`Nova Simulação`)**: inicie com `./mvnw compile exec:java -Dexec.mainClass=br.com.ifba.simulacao.ApexOptimaDemoLauncher`. Mostre os 6 cenários pré-definidos, a calibração de pit lane de cada circuito com fonte/proveniência e a validação instantânea (ex.: tente colocar piloto alvo e rival iguais ou combustível acima de 115 kg).
2. **Demo Principal — Interlagos (Padrão State + Strategy em ação)**: selecione **Interlagos — Oportunidade de Safety Car** e clique em **Iniciar Simulação no Pit-Wall**.
   - Sob **Bandeira Verde** (V62/71, 10 voltas restantes, Médio com 17 voltas, Duro prévio): o motor calcula ganho de pneu de `+15,554 s` contra perda de pit de `20,800 s` e recomenda **FICAR NA PISTA (+5,246 s)** — observe a curva no gráfico de ganho acumulado permanecendo abaixo da linha `0,0 s`.
   - Com a simulação **pausada**, clique em **SC** (`Safety Car`). Instantaneamente, sem avançar nenhuma volta, a perda cai para `11,378 s` (economia de `9,422 s`), a curva cruza a linha zero e a chamada vira para **BOX NESTA VOLTA → MACIO (+4,176 s)**.
3. **Contraexemplos (provando que não há regras fixas)**:
   - Clique em **Setup** e abra **Interlagos — Pneus Jovens sob Safety Car** (Médio com 12 voltas): mesmo sob SC, o ganho de pneu cai para `10,384 s` (< `11,378 s`) e o motor recomenda **FICAR NA PISTA (+0,994 s)**.
   - Volte ao **Setup**, selecione o cenário principal e troque apenas o circuito para **Marina Bay 2025** (note que o sistema preserva as **10 voltas restantes**, ajustando automaticamente para V53/62). Sob SC, o pit longo de `15,918 s` supera o ganho de `15,554 s` e faz **FICAR NA PISTA** vencer por `0,364 s`.
4. **Dilemas Avançados**: demonstre rapidamente **Sakhir (Undercut)**, **Suzuka (Tráfego no Retorno / Overcut)** ou **Silverstone (Cliff Térmico + Alerta de Combustível < 0,800 kg + Regra dos 2 Compostos)**.
5. **Execução, Pit Stop, Chegada e Replay**: em Interlagos sob SC, clique em **Confirmar Box** (mostre que pode clicar em **Cancelar Box** antes da volta avançar), confirme novamente para **Macio**, clique em **▶ Iniciar** (velocidade `2x` ou `4x`), acompanhe a parada ser debitada uma única vez e a relargada em Bandeira Verde até a **Classificação Final**, e finalize clicando em **⟳ Replay** (mostrando determinismo exato) e **Gestão** (no modo Spring Boot) para comprovar a preservação do CRUD de usuários e perfis.

---

## Atividades do Curso
- [Atividade 01: Documento de Especificação de Requisitos (DER)](ATIVIDADES/ATIVIDADE%2001%20-%20DOCUMENTO%20REQUISITOS/DER.md)
- [Atividade 02: Exercícios LearnGit (Local)](ATIVIDADES/ATIVIDADE%2002%20-%20LEARNGIT)
- [Atividade 03: Exercícios LearnGit (Remote) e Pull Request](ATIVIDADES/ATIVIDADE%2003%20-%20LEARNGIT)
- [Atividade 04: Projeto e Tela de Login](ATIVIDADES/ATIVIDADE%2004%20-%20PROJETO%20E%20TELA%20LOGIN)
- [Atividade 05: Tela de Cadastro](ATIVIDADES/ATIVIDADE%2005%20-%20TELA%20CADASTRO)
- [Atividade 06: Validação de Cadastro](ATIVIDADES/ATIVIDADE%2006%20-%20VALIDA%C3%87%C3%83O%20CADASTRO)
- [Atividade 07: Classe Usuário](ATIVIDADES/ATIVIDADE%2007%20-%20CLASSE%20USUARIO)
- [Atividade 08: Diagrama de Usuário](ATIVIDADES/ATIVIDADE%2008%20-%20DIAGRAMA%20DE%20USUARIO)
- [Atividade 09: Interface](ATIVIDADES/ATIVIDADE%2009%20-%20INTERFACE)
- [Atividade 10: Testes](ATIVIDADES/ATIVIDADE%2010%20-%20TESTES)
- [Atividade 11: Relacionamento](ATIVIDADES/ATIVIDADE%2011%20-%20RELACIONAMENTO)
- [Atividade 12: Herança](ATIVIDADES/ATIVIDADE%2012%20-%20HERAN%C3%87A)
- [Atividade 13: Polimorfismo](ATIVIDADES/ATIVIDADE%2013%20-%20POLIMORFISMO)
- [Atividade 14: JPA e Hibernate](ATIVIDADES/ATIVIDADE%2014%20-%20JPA%20E%20HIBERNATE)
- [Atividade 15: Collections](ATIVIDADES/ATIVIDADE%2015%20-%20COLLECTIONS)
- [Atividade 18: Migrations](ATIVIDADES/ATIVIDADE%2018%20-%20MIGRATIONS)
- [Atividade 19: DAO](ATIVIDADES/ATIVIDADE%2019%20-%20DAO)
- [Atividade 20: Arquitetura em camadas](ATIVIDADES/ATIVIDADE%2020%20-%20CAMADAS)
- [Atividade 22: Spring no desktop](ATIVIDADES/ATIVIDADE%2022%20-%20SPRING)

## Atividade 22 — Spring no desktop

Execute `./mvnw spring-boot:run` para abrir a tela de login ou rode `br.com.ifba.ApexOptimaApplication` na IDE. O starter básico carrega o contexto Spring. As telas Swing são criadas na thread gráfica conforme o usuário navega. Cada formulário tem sua própria instância e recebe as dependências pelo construtor.

A conexão PostgreSQL é configurada em `src/main/resources/application.properties`. Para usar outro banco, defina `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` e `SPRING_DATASOURCE_PASSWORD` no ambiente, ou preencha essas propriedades em `config/application.properties` na raiz do projeto. Esse arquivo local é ignorado pelo Git. Na inicialização, o Flyway aplica as migrations e o Hibernate valida o schema. Para executar só essa verificação, use `./mvnw spring-boot:run -Dspring-boot.run.arguments=--validar-banco`.

A suíte de integração continua usando as variáveis `APEXOPTIMA_TEST_*` da Atividade 18. Execute `./mvnw -Pintegracao clean verify` com um banco de testes. Os testes de serviço usam os DAOs em memória e podem ser executados com `./mvnw -Dtest='*ServiceTest' test`.

## Atividade 20 — Arquitetura em camadas

As telas de usuários e perfis chamam os controllers. Cada controller recebe a interface do seu service, que recebe a interface do DAO. A classe `ApexOptima` monta essas dependências na inicialização.

Na tela de login, use **Cadastre-se** para criar um usuário. Entre com o login e a senha cadastrados para abrir a listagem. Nela você pode buscar, cadastrar, editar e excluir usuários. Deixe os dois campos de senha vazios na edição para manter a senha atual. O botão **Perfis** abre a manutenção de perfis. Selecione um perfil para editar ou excluir, ou clique em **Novo** para iniciar um cadastro.

`UsuarioService` valida os campos obrigatórios, o CPF, o login e a confirmação da senha. `PerfilService` verifica o nome obrigatório e único e os limites de nome e descrição. Para testar essas regras sem configurar o banco, execute `./mvnw -Dtest='*ServiceTest' test`. Os resultados dos testes, da verificação das telas e da busca por imports de persistência estão na [evidência da atividade](ATIVIDADES/ATIVIDADE%2020%20-%20CAMADAS/verificacao.txt).

## Atividade 19: Camada de acesso a dados

`PersistenceEntity`, em `infrastructure.entity`, centraliza o ID `Long` com `@MappedSuperclass`, `@Id` e `@GeneratedValue(IDENTITY)`. As entidades JPA `Usuario` e `Perfil` herdam esse ID. A migration V4 cria `perfis`, sem alterar as migrations anteriores. Os relacionamentos com perfis continuam `@Transient`; `Session` permanece um objeto da estratégia de corrida, sem mapeamento JPA.

`GenericIDao<Entity extends PersistenceEntity>` declara `save`, `update`, `delete`, `findById` e `findAll`. `GenericDao` recebe `Class<Entity>` e concentra as operações em um único fluxo com `try/catch/finally`: as escritas iniciam e confirmam uma transação, revertem uma transação ainda ativa quando há falha e sempre fecham o `EntityManager`. `PersistenciaException` mantém a causa original; erros adicionais de rollback ou fechamento ficam como exceções suprimidas. As consultas também fecham o manager, e `findById` retorna `null` para um ID ausente. `JPAUtil` reutiliza o factory durante a aplicação, mas cria um manager por operação.

`UsuarioDao`/`UsuarioIDao` acrescentam `findByLogin` e a busca por nome ou login; `PerfilDao`/`PerfilIDao` acrescentam `findByNome`. As consultas usam parâmetros JPQL. Os construtores aceitam um fornecedor de managers para testes com banco isolado; as telas recebem `UsuarioIDao`, permitindo uma implementação falsa em memória nos testes da interface.

Cadastro, listagem, busca, edição e exclusão agora chamam o DAO. No cadastro, o menu **Usuários → Listar usuários** abre a listagem. A edição mantém a senha atual quando a nova senha fica em branco, e a exclusão pede confirmação. `SwingWorker` executa o acesso ao banco fora da thread gráfica; `TarefaDaInterface` apresenta os erros do domínio sem expor os detalhes do banco. Nenhuma tela importa JPA ou trata transações. A demonstração de autenticação da tela de login continua com as credenciais fictícias das atividades anteriores.

`ApexOptima` inicializa migrations/JPA antes de abrir a interface e fecha o factory ao encerrar. `TelaLogin.main` delega a esse ponto de entrada e mantém a opção `--validar-banco`. O `persistence.xml.exemplo` registra as duas entidades; no arquivo local, mantenha também a entrada de `Perfil`. As credenciais reais ficam somente no `persistence.xml` ignorado pelo Git.

Verificação sem banco: `./mvnw clean test` executa 48 testes. A suíte completa com o perfil `integracao` executa 55 testes, incluindo CRUD de ambas as entidades, rollback após violações de restrições, reabertura do banco e fechamento dos managers. Use as variáveis `APEXOPTIMA_TEST_JDBC_URL`, `APEXOPTIMA_TEST_DB_USER` e `APEXOPTIMA_TEST_DB_PASSWORD` descritas na Atividade 18:

```bash
./mvnw -B -Pintegracao clean verify
```

Os testes criam schemas aleatórios e removem somente seus próprios schemas. A verificação desta entrega usou PostgreSQL descartável na porta local 55419, sem acessar o banco configurado no arquivo local. Os logs reais da suíte, da inicialização e da interface ficam em `ATIVIDADES/ATIVIDADE 19 - DAO`.

## Atividade 18: Versionando o banco com Flyway

O início de `TelaLogin` chama `BancoDados.inicializar()`: o Flyway aplica as migrations de `src/main/resources/db/migration` antes de o Hibernate validar a unidade `apexoptimaPU`. V1 cria `usuarios`, V2 acrescenta `criado_em` e preenche os registros anteriores com `CURRENT_TIMESTAMP`, e V3 torna essa coluna obrigatória. `Usuario.criadoEm` usa `Instant` e corresponde a `TIMESTAMP(6) WITH TIME ZONE` no PostgreSQL.

Copie `src/main/resources/META-INF/persistence.xml.exemplo` para `persistence.xml` na mesma pasta, preencha a conexão local e mantenha `hibernate.hbm2ddl.auto=validate`. O arquivo local continua ignorado pelo Git. Para executar apenas a migração e a validação, sem abrir o Swing:

```bash
./mvnw compile exec:java -Dexec.mainClass=br.com.ifba.login.view.TelaLogin -Dexec.args=--validar-banco
```

Sem `-Dexec.args=--validar-banco`, o mesmo comando abre a tela de login após validar o banco. As telas continuam usando o repositório em memória da Atividade 15; nesta atividade, o JPA verifica o schema na inicialização. A [documentação da atividade](ATIVIDADES/ATIVIDADE%2018%20-%20MIGRATIONS) contém a reprodução do banco vazio, os comandos dos testes, os logs e o print das três linhas de `flyway_schema_history`. A suíte com PostgreSQL passou com 40 testes, incluindo os 36 anteriores.

## Atividade 14: JPA e Hibernate

`Usuario` foi mapeado com Jakarta Persistence para a tabela `usuarios`, com ID gerado pelo banco, colunas nomeadas, login único e status como texto. O projeto usa Hibernate e o driver PostgreSQL. A configuração local fica em `src/main/resources/META-INF/persistence.xml`, ignorada pelo Git; o modelo sem credenciais está em `persistence.xml.exemplo` na mesma pasta.

As telas Swing de listagem e edição foram adicionadas à tela de cadastro existente, sem operações JPA. A documentação, as prévias das telas e as instruções de execução estão na [pasta da atividade](ATIVIDADES/ATIVIDADE%2014%20-%20JPA%20E%20HIBERNATE). A resposta sobre os campos que devem ficar fora da listagem está em [RETROSPECTIVA.md](RETROSPECTIVA.md). Os 35 testes anteriores seguem passando e um teste de inicialização do Hibernate foi acrescentado.

## Atividade 15: Collections, Generics e Map

`RepositorioUsuarioEmMemoria` mantém os usuários em uma `List<Usuario>` e um índice `Map<String, Usuario>` por login. O generics limita os elementos aos tipos declarados. Cada cadastro válido alimenta as duas coleções; um login duplicado lança `IllegalArgumentException` antes de alterar qualquer uma delas. Usuários nulos e logins nulos ou em branco também são rejeitados. `buscarPorLogin` usa o login exato, diferencia maiúsculas de minúsculas e devolve `null` quando não há cadastro. `listarTodos` devolve uma cópia não modificável da lista para proteger a consistência do índice.

`Usuario.equals` e `hashCode` usam o login, pois ele identifica cada cadastro. Dois objetos distintos com o mesmo login são reconhecidos por `List.contains`, mesmo que tenham outros dados diferentes. Antes da implementação de `equals`, o experimento retornou `false`; depois, retornou `true`, comportamento também coberto por `UsuarioTest`. Usuários sem login só são iguais à própria instância. Defina o login antes de cadastrar e mantenha-o estável depois do cadastro, pois ele é a identidade do usuário e a chave do índice.

A busca foi implementada primeiro com um `for` na lista e depois substituída por `Map.get`; as duas versões estão nos commits desta atividade. Comparação:

Com 10 usuários, o `for` pode fazer até 10 comparações (O(n)); o `HashMap` faz a consulta em tempo médio O(1).<br>
Com 10.000 usuários, o `for` pode fazer até 10.000 comparações; o tempo médio da consulta no `HashMap` continua O(1), usando memória adicional para o índice.

A tela de cadastro chama `cadastrar` após validar e preencher o usuário, e só mostra sucesso quando o repositório aceita o cadastro. O login duplicado mostra uma mensagem de erro. A mesma instância do repositório é passada entre as telas de login e cadastro, preservando os registros ao voltar e reabrir o formulário durante a execução. Os dados são mantidos apenas em memória e são perdidos ao encerrar a aplicação.

`RepositorioUsuarioEmMemoriaTest` cobre cadastro, busca entre dois usuários, login inexistente, duplicidade sem alteração dos registros, repositório vazio, proteção da lista e entradas inválidas. `UsuarioTest` cobre igualdade pela lista e consistência do hash. A evidência da suíte completa, incluindo os testes das atividades anteriores, fica em `ATIVIDADES/ATIVIDADE 15 - COLLECTIONS`.

## Atividade 13: Polimorfismo

Os testes de `Session` já verificavam que a sessão delega a perda de tempo ao estado atual e passa a usar outro resultado quando o estado muda. A atividade de polimorfismo torna explícito o outro lado dessa relação: `SessionStateDemo.calculateStrategyTime(double, AbstractSessionState)` recebe um tipo geral e é chamado no `main` com `GreenFlagState`, `SafetyCarState` e `VirtualSafetyCarState`. O método herdado `addPitLaneLossTo` chama `getPitLaneLossSeconds`, que cada estado sobrescreve; por isso a mesma chamada devolve 121,5 s sob bandeira verde e 112,0 s sob Safety Car para um tempo base de 100 s, sem verificar a classe do objeto.

`SessionTest` cobre a delegação e a troca de estado; `SessionStateTest` cobre as implementações dos estados; `SessionStateDemoTest` verifica cada estado pela nova chamada que recebe o tipo geral. Os valores se repetem nos testes porque o objetivo aqui é mostrar por qual caminho o polimorfismo acontece, não introduzir outra regra de cálculo.

### Sobrecarga dos construtores de `Usuario`

- `Usuario()` é usado no cadastro Swing, que cria o objeto após validar as entradas e preenche seus dados com setters.
- `Usuario(nome, cpf, genero, dataNascimento, telefone, email, login, senha)` permite criar um usuário quando todos os dados já estão disponíveis, sem uma sequência de setters.

## Como executar

Requisito: **JDK 25**.

### Executar os testes

Linux/macOS:

```bash
./mvnw clean test
```

Windows:

```bat
mvnw.cmd clean test
```

### Compilar o projeto

```bash
./mvnw package
```

A aplicação gráfica pode ser iniciada pela classe
`br.com.ifba.ApexOptimaApplication` na IDE ou pelo comando `./mvnw spring-boot:run`.


## Stack Tecnológica
- **Java SE 25** (JDK 25)
- **Maven** (Gerenciamento de dependências)
- **Spring Boot 4.1.2**, **Hibernate** e **PostgreSQL** (injeção de dependências e persistência)
