# Roteiro de Apresentação e Guia de Arguição — ApexOptima

Este roteiro foi desenhado ponto a ponto sobre a planilha de avaliação da disciplina de **Programação Orientada a Objetos**, garantindo cobertura completa de todos os **10,0 pontos**.

---

## 1. Checklist Direto da Planilha do Professor (10,0 pontos)

| Critério da Planilha | Peso | Onde comprovar no projeto |
| :--- | :---: | :--- |
| **Interface e usabilidade** | 0,5 | `TelaLogin`, `TelaNovaSimulacao`, `TelaPitWallSimulacao` (tema escuro F1, torre de 20 carros, gráficos Java2D, `TelaHistoricoSimulacoes`, CRUD de Usuários/Perfis). |
| **Apresentação oral** | 0,5 | Roteiro cronometrado de ~7 minutos abaixo. |
| **Arguição** | 1,5 | Banco de 10 perguntas prováveis e respostas técnicas na Seção 3 abaixo. |
| **Diagrama de Classes (≥ 8 relações + coerência)** | 1,0 | [DIAGRAMA_CLASSES.md](DIAGRAMA_CLASSES.md) com **11 relacionamentos JPA** + padrões GoF 100% alinhados ao código. |
| **Git/GitHub (commits, branches, PRs, docs)** | 1,0 | Histórico em *Conventional Commits*, branches `feature/*`, PRs `#18`–`#35` mesclados em `main`, `README.md`, `SOLID.md`, `DIAGRAMA_CLASSES.md`. |
| **Mínimo de 8 relações implementadas (JPA)** | 1,0 | **11 relacionamentos JPA** (`@OneToOne`, `@ManyToOne`, `@OneToMany`, `@ManyToMany`) em `Usuario`, `Perfil`, `EquipeEntity`, `PilotoEntity`, `CircuitoEntity`, `CalibracaoPitEntity`, `CorridaSimuladaEntity`, `ParadaBoxEntity`, `RecomendacaoEstrategiaEntity` + Flyway `V5` + `RelacionamentosJpaIT`. |
| **Tela de login** | 0,5 | `TelaLogin` com PBKDF2 (`Usuario.autenticar`), cadastro com validação de CPF e palavras proibidas, e acesso direto ao simulador e à gestão. |
| **Funcionalidades (CRUD) completas** | 0,5 | CRUD completo de **Usuários** (buscar, cadastrar, editar, excluir), **Perfis** (listar, cadastrar, editar, excluir) e **Simulações Salvas** (salvar snapshot completo, listar histórico, excluir em cascata). |
| **Orientação a objetos** | 0,5 | Encapsulamento, Herança (`PersistenceEntity`, `AbstractSessionState`, `AbstractTireDegradationStrategy`), Polimorfismo (`SessionState`, `TireDegradationStrategy`), Interfaces (`Autenticavel`, `SessionState`, `TireDegradationStrategy`), Padrões GoF (**State**, **Strategy**, **Immutable Snapshot**). |
| **Arquitetura em camadas e Spring** | 1,0 | Separação `View (Swing) → Controller → Service → Repository (Spring Data JPA)` + Núcleo de Domínio 100% Java puro verificado por teste automatizado (`ArchitectureAndUiLifecycleTest`). |
| **Spring Data JPA e boas práticas** | 0,5 | `UsuarioRepository`, `PerfilRepository`, `EquipeRepository`, `PilotoRepository`, `CircuitoRepository`, `CorridaSimuladaRepository`, `ParadaBoxRepository`, `RecomendacaoEstrategiaRepository` com `@EntityGraph`, `FetchType.LAZY`, `@Transactional` e Flyway `V1`–`V5` (`ddl-auto=validate`). |
| **SOLID, Lombok e Log** | 0,5 | Auditoria em [SOLID.md](SOLID.md), Lombok (`@Getter`, `@Setter`, `@NoArgsConstructor`, `@RequiredArgsConstructor`, `@Slf4j`) e logging estruturado em `logs/app.log`. |
| **Testes** | 0,5 | **98 testes JUnit 5** (unitários de domínio, regressão matemática ao milissegundo, serviços, arquitetura e testes de integração com PostgreSQL isolado). |

---

## 2. Roteiro Falado da Apresentação (7 a 8 minutos — Português do Brasil)

### Bloco 1 — Abertura e Propósito (1 min)
> *"Bom dia/boa tarde, professor(a). Meu projeto é o **ApexOptima**, um motor de estratégia e telemetria para Fórmula 1 em tempo real construído em Java 25, Swing, Spring Boot, Spring Data JPA, Flyway e PostgreSQL.*
> *Na Fórmula 1, uma decisão de pit stop sob Safety Car precisa ser tomada em segundos e depende de física real: degradação não-linear de pneus, perda específica de cada circuito no pit lane, combustível, tráfego em ar sujo e regulamento da FIA. No ApexOptima, nada é hardcoded — o motor calcula tudo matematicamente a partir das regras que especifiquei no DER/SRS da Atividade 01."*

### Bloco 2 — Login, CRUD Completo e Arquitetura Spring (1,5 min)
*(Abra com `./mvnw spring-boot:run`; se estiver sem PostgreSQL na sala, mencione o modo completo e use `ApexOptimaDemoLauncher` para o simulador).*
> *"A aplicação inicia na **Tela de Login** (`TelaLogin`), autenticando contra o PostgreSQL com hash PBKDF2 com salt e mantendo o cadastro de novos usuários com validação de CPF, campos obrigatórios e termos reservados externos (`login.properties`).*
> *Após o login, entramos na tela **Nova Simulação**, com acesso direto no cabeçalho à **Gestão de Usuários**, **Perfis** e ao **Histórico DB**. Mostro rapidamente o CRUD completo de usuários e perfis — busca, cadastro, edição preservando senha em branco e exclusão com confirmação — tudo passando por `View → Controller → Service → Repository` (Spring Data JPA) fora da thread gráfica."*

### Bloco 3 — Demonstração ao Vivo no Pit-Wall F1 (2,5 min)
1. **Tela Nova Simulação**:
   > *"Aqui temos 5 circuitos calibrados por temporada (Interlagos 2025, Silverstone 2026, Sakhir 2025, Suzuka 2026 e Marina Bay 2025), com perdas de pit lane medidas nos briefings oficiais da F1 para Bandeira Verde e estimativas transparentes para VSC e Safety Car baseadas no estudo OpenF1 (0,645 e 0,547), além do override do debrief da McLaren em Suzuka 2026. Os inputs são validados em tempo real em português."*
2. **Cenário Principal — Interlagos (Padrão State em ação)**:
   - Clique em **Interlagos — Oportunidade de Safety Car** → **Iniciar Simulação no Pit-Wall**.
   > *"Estamos na Volta 62 de 71 em Interlagos (10 voltas finais), com Charles Leclerc em P3 usando Médio com 17 voltas e Duro já usado (regra FIA de 2 compostos cumprida). Sob **Bandeira Verde**, o motor soma o desgaste quadrático `BR-STR-03` e calcula que trocar para Macio novo ganha `+15,554 s` de ritmo, mas o pit custa `20,800 s` — saldo de `-5,246 s`. Por isso ele recomenda **FICAR NA PISTA**, e o gráfico de ganho acumulado fica abaixo da linha zero."*
   - **Com a corrida pausada, clique em `SC` (Safety Car)**:
   > *"Agora observe o padrão GoF **State** acontecendo ao vivo: ao trocar para **Safety Car**, sem avançar nenhuma volta, `Session` muda o estado para `SafetyCarState` calibrado para Interlagos (`11,378 s`, economia de `9,422 s`). Instantaneamente a curva cruza a linha zero e a recomendação vira para **BOX NESTA VOLTA → MACIO (+4,176 s)**."*
3. **Contraexemplos (provando que não existe recomendação fixa)**:
   > *"Para provar que o motor não grita 'box' em qualquer Safety Car, temos dois contraexemplos imediatos:*
   > - *Em **Interlagos com Médio mais jovem (12 voltas)**, mesmo sob SC, o ganho de pneu cai para `10,384 s < 11,378 s`, então **Ficar na pista vence por 0,994 s**.*
   > - *Em **Marina Bay sob SC** com o mesmo pneu de 17 voltas, o pit lane longo de Singapura (`15,918 s`) supera o ganho de `15,554 s`, e **Ficar na pista vence por 0,364 s**.*
   > *Também temos cenários prontos de **Undercut em Sakhir**, **Retorno bloqueado por tráfego em Suzuka (Overcut)** e **Cliff térmico + alerta de combustível abaixo de 0,800 kg (Parque Fechado) em Silverstone**."*
4. **Execução, Pit Stop, Persistência no PostgreSQL e Replay**:
   - Em Interlagos SC, clique em **Confirmar Box** (mostre que vira **Cancelar Box** antes da volta avançar), avance em velocidade `2x`/`4x` até a **Classificação Final**, clique em **Salvar DB** (no modo Spring) e depois em **⟳ Replay** para provar o determinismo.

### Bloco 4 — POO, Padrões GoF, JPA (11 Relacionamentos) e Diagrama de Classes (1,5 min)
*(Abra [DIAGRAMA_CLASSES.md](DIAGRAMA_CLASSES.md) e rapidamente `Session.java`, `TireDegradationStrategy.java` e `CorridaSimuladaEntity.java`).*
> *"No código, aplico POO de forma estruturada:*
> - ***Herança e Polimorfismo**: `PersistenceEntity` (`@MappedSuperclass`) centraliza o ID das 9 entidades; `AbstractSessionState` e `AbstractTireDegradationStrategy` concentram a lógica comum enquanto as subclasses sobrescrevem o comportamento específico.*
> - ***Padrões GoF**: **State** nas bandeiras (`SessionState`), **Strategy** nos compostos de pneu (`TireDegradationStrategy`) e **Immutable Snapshot** (`CarStateSnapshot`, `RaceSnapshot`) para desacoplar simulação e UI.*
> - ***Persistência JPA com 11 relacionamentos reais** (Flyway `V5` + Hibernate `validate`): temos `@OneToOne` (`CircuitoEntity ↔ CalibracaoPitEntity`), `@ManyToMany` (`Usuario ↔ Perfil` em `usuario_perfis`), e vários `@OneToMany / @ManyToOne` ligando `Equipe`, `Piloto`, `Usuario`, `Circuito`, `CorridaSimulada`, `ParadaBox` e `RecomendacaoEstrategia` — todos coerentes com o Diagrama de Classes.*
> - ***SOLID, Lombok e Logs**: injeção por interfaces (DIP), responsabilidade única separando núcleo puro de domínio da camada Spring/JPA (verificado por teste), Lombok reduzindo boilerplate e SLF4J gravando logs estruturados."*

### Bloco 5 — Git/GitHub e Testes Automatizados (1 min)
*(Mostre o `git log --oneline --graph` ou a aba Pull Requests no GitHub e rode `./mvnw test` se quiser).*
> *"Todo o projeto foi desenvolvido com branches `feature/*`, commits semânticos e Pull Requests sequenciais e revisáveis até o `main`. A suíte conta com **98 testes JUnit 5** — cobrindo regressão matemática ao milissegundo, regras FIA, isolamento do domínio puro, concorrência assíncrona na UI e integração real com PostgreSQL descartável validando todas as 5 migrations Flyway e os 11 relacionamentos JPA. Obrigado, estou à disposição para perguntas!"*

---

## 3. Guia de Arguição (Perguntas Prováveis do Professor + Respostas Prontas)

1. **"Onde estão os 8+ relacionamentos JPA no seu código?"**
   - *Resposta:* Em [DIAGRAMA_CLASSES.md](DIAGRAMA_CLASSES.md) há a lista dos **11 relacionamentos**: `Usuario → Perfil` (`@ManyToOne` `perfilAtivo`), `Usuario ↔ Perfil` (`@ManyToMany` `usuario_perfis`), `EquipeEntity ↔ PilotoEntity` (`@OneToMany`/`@ManyToOne`), `CircuitoEntity ↔ CalibracaoPitEntity` (`@OneToOne`), `CorridaSimuladaEntity → Usuario`, `Circuito`, `PilotoAlvo`, `PilotoRival` (`@ManyToOne`), `CorridaSimuladaEntity ↔ ParadaBoxEntity` (`@OneToMany`), `ParadaBoxEntity → PilotoEntity` (`@ManyToOne`) e `CorridaSimuladaEntity ↔ RecomendacaoEstrategiaEntity` (`@OneToMany`), todos testados em `RelacionamentosJpaIT`.

2. **"Qual a diferença entre o padrão State e o padrão Strategy no ApexOptima?"**
   - *Resposta:* **State** (`SessionState`) modela o **estado global mutável** da sessão de corrida (Verde, VSC, SC, Vermelha), onde a transição altera o comportamento inteiro de pit loss, ritmo, consumo e DRS. **Strategy** (`TireDegradationStrategy`) encapsula **algoritmos intercambiáveis** de cálculo de desgaste por composto (Macio, Médio, Duro), selecionados via `TireStrategyFactory` sem `if/else` espalhado no motor.

3. **"Como você garantiu o isolamento da camada de domínio (Arquitetura em Camadas / SOLID)?"**
   - *Resposta:* O núcleo (`sessao.*` e `simulacao.{circuito,pneu,fisica,modelo,estrategia,motor}`) é 100% Java puro sem nenhum import de Swing, Spring ou JPA — isso é garantido automaticamente pelo teste `ArchitectureAndUiLifecycleTest`. A persistência vive em `simulacao.persistence` (`Entity → Repository → Service → Controller`), que traduz os snapshots imutáveis para entidades JPA.

4. **"Por que usar `FetchType.LAZY` nos relacionamentos e `@EntityGraph` nos repositórios?"**
   - *Resposta:* `LAZY` evita carregar grafos inteiros desnecessariamente (problema N+1 / overhead de memória). Quando a consulta realmente precisa dos objetos associados (como `CorridaSimuladaRepository.findAllOrdenadasComRelacoes()`), `@EntityGraph` busca tudo em uma única query com `JOIN`, evitando `LazyInitializationException` fora da transação.

5. **"Como o Flyway e o Hibernate trabalham juntos?"**
   - *Resposta:* O Flyway é o único dono da evolução do schema (`V1` a `V5` em `src/main/resources/db/migration`), nunca alterando migrations antigas. O Hibernate roda com `ddl-auto=validate`, apenas conferindo se as entidades JPA correspondem exatamente às tabelas criadas pelo Flyway.

6. **"A recomendação de estratégia é fixa (hardcoded) nos cenários?"**
   - *Resposta:* Não. Os cenários apenas configuram condições iniciais (circuito, volta, composto, idade, combustível, bandeira). O `RaceStrategyOptimizer` simula todas as combinações legais de volta de parada e composto até a volta final usando as equações quadráticas `BR-STR-03` e escolhe o menor tempo total. Prova disso são os contraexemplos (Interlagos 12v e Marina Bay SC) e a mudança instantânea ao alternar a bandeira.

7. **"Como você evita travar a interface Swing durante cálculos ou acesso ao banco?"**
   - *Resposta:* Acesso ao banco usa `TarefaDaInterface` (`SwingWorker`), e o cockpit pit-wall usa `SimulationWorkerQueue`, que executa cálculos fora da EDT e utiliza um contador monotônico (`AtomicLong`) para descartar resultados obsoletos se o usuário clicar rápido em várias bandeiras.

8. **"Onde você usou Lombok e Logs?"**
   - *Resposta:* Lombok gera getters/setters/construtores/toString nas entidades e injeção por construtor (`@RequiredArgsConstructor`) nos services/controllers, e `@Slf4j` registra eventos estruturados (autenticação, persistência, transições de bandeira, erros sem expor detalhes internos ao usuário) em `logs/app.log`.

9. **"Como funciona a segurança das senhas no login?"**
   - *Resposta:* `Usuario.setPassword` usa `Pbkdf2PasswordEncoder` do Spring Security Crypto com salt aleatório por senha (prefixo `{pbkdf2}`), mantendo compatibilidade de leitura com contas legadas, conforme testado em `SpringDataRepositoryIT`.

10. **"Onde posso ver os princípios SOLID aplicados?"**
    - *Resposta:* Além da auditoria documentada em [SOLID.md](SOLID.md): **SRP** (separação física, otimização, motor, persistência e UI), **OCP** (novos circuitos via `circuitos.properties` e novos compostos/bandeiras via interfaces), **LSP** (`AbstractSessionState` e `AbstractTireDegradationStrategy`), **ISP** (`Autenticavel`, `SimulacaoPersistenciaIController`, `UsuarioIService`), **DIP** (controllers e services dependem de interfaces injetadas pelo Spring).
