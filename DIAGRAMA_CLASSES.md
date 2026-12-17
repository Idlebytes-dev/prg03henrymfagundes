# Diagrama de Classes — ApexOptima

Este documento apresenta os diagramas de classes atualizados do **ApexOptima**, 100% coerentes com o código-fonte em `src/main/java/br/com/ifba` e com as migrations Flyway (`V1`–`V5`).

---

## 1. Camada de Persistência (9 Entidades JPA e 11 Relacionamentos)

```mermaid
classDiagram
    direction LR

    class PersistenceEntity {
        <<MappedSuperclass>>
        -Long id
        +getId() Long
    }

    class Autenticavel {
        <<interface>>
        +autenticar(String login, String senha) boolean
    }

    class Usuario {
        -String name
        -String cpf
        -String email
        -String login
        -String password
        -Status status
        -Instant criadoEm
        +autenticar(String login, String senha) boolean
        +adicionarPerfil(Perfil perfil) void
    }

    class Perfil {
        -String nome
        -String descricao
    }

    class EquipeEntity {
        -String nome
        -String corHex
        +adicionarPiloto(PilotoEntity piloto) void
    }

    class PilotoEntity {
        -Integer numeroCarro
        -String codigo
        -String nomeCompleto
        -Long offsetRitmoMs
    }

    class CircuitoEntity {
        -String codigo
        -String nome
        -String nomeOficial
        -String pais
        -Integer temporada
        -Integer totalVoltas
        -Integer extensaoMeters
        -Long tempoVoltaBaseMs
        -Double fatorAbrasividade
        +definirCalibracaoPit(CalibracaoPitEntity calibracao) void
    }

    class CalibracaoPitEntity {
        -Long perdaVerdeMs
        -Long perdaVscMs
        -Long perdaScMs
        -Long servicoBaselineMs
        -ValueProvenance provenienciaVerde
        -ValueProvenance provenienciaVsc
        -ValueProvenance provenienciaSc
    }

    class CorridaSimuladaEntity {
        -String cenarioId
        -String cenarioNome
        -Integer voltasConcluidas
        -Integer totalVoltas
        -FlagStatus bandeiraFinal
        -Boolean finalizada
        -Instant criadoEm
        +adicionarParada(ParadaBoxEntity parada) void
        +adicionarRecomendacao(RecomendacaoEstrategiaEntity rec) void
    }

    class ParadaBoxEntity {
        -Integer volta
        -TireCompound compostoAnterior
        -TireCompound compostoNovo
        -FlagStatus bandeiraParada
        -Long perdaPitMs
        -Integer posicaoAntes
        -Integer posicaoDepois
    }

    class RecomendacaoEstrategiaEntity {
        -Integer voltaAvaliacao
        -CallType tipoChamada
        -String titulo
        -TireCompound compostoRecomendado
        -Integer voltaPitRecomendada
        -Long ganhoEsperadoMs
        -RiskLevel nivelRisco
        -String explicacao
    }

    PersistenceEntity <|-- Usuario
    PersistenceEntity <|-- Perfil
    PersistenceEntity <|-- EquipeEntity
    PersistenceEntity <|-- PilotoEntity
    PersistenceEntity <|-- CircuitoEntity
    PersistenceEntity <|-- CalibracaoPitEntity
    PersistenceEntity <|-- CorridaSimuladaEntity
    PersistenceEntity <|-- ParadaBoxEntity
    PersistenceEntity <|-- RecomendacaoEstrategiaEntity
    Autenticavel <|.. Usuario

    Usuario "*" --> "0..1" Perfil : perfilAtivo (@ManyToOne)
    Usuario "*" -- "*" Perfil : perfis / usuario_perfis (@ManyToMany)
    EquipeEntity "1" *-- "*" PilotoEntity : pilotos (@OneToMany / @ManyToOne)
    CircuitoEntity "1" -- "1" CalibracaoPitEntity : calibracaoPit (@OneToOne)
    Usuario "0..1" <-- "*" CorridaSimuladaEntity : usuario (@ManyToOne)
    CircuitoEntity "1" <-- "*" CorridaSimuladaEntity : circuito (@OneToMany / @ManyToOne)
    PilotoEntity "1" <-- "*" CorridaSimuladaEntity : pilotoAlvo (@ManyToOne)
    PilotoEntity "1" <-- "*" CorridaSimuladaEntity : pilotoRival (@ManyToOne)
    CorridaSimuladaEntity "1" *-- "*" ParadaBoxEntity : paradas (@OneToMany / @ManyToOne)
    PilotoEntity "1" <-- "*" ParadaBoxEntity : piloto (@ManyToOne)
    CorridaSimuladaEntity "1" *-- "*" RecomendacaoEstrategiaEntity : recomendacoes (@OneToMany / @ManyToOne)
```

---

## 2. Mapa Auditável dos 11 Relacionamentos JPA Implementados

Todos os relacionamentos abaixo estão mapeados nas entidades JPA, versionados na migration `V5__criar_relacionamentos_jpa_apexoptima.sql`, validados pelo Hibernate (`ddl-auto=validate`) e testados ponta a ponta em PostgreSQL no teste `RelacionamentosJpaIT`.

| # | Origem → Destino | Cardinalidade | Anotação JPA | Chave / Tabela no PostgreSQL | Classe no Código |
| :-: | :--- | :---: | :--- | :--- | :--- |
| 1 | `Usuario` → `Perfil` (`perfilAtivo`) | `N:1` | `@ManyToOne` | `usuarios.perfil_ativo_id → perfis.id` | `Usuario.java` |
| 2 | `Usuario` ↔ `Perfil` (`perfis`) | `N:N` | `@ManyToMany` / `@JoinTable` | `usuario_perfis (usuario_id, perfil_id)` | `Usuario.java`, `Perfil.java` |
| 3 | `EquipeEntity` ↔ `PilotoEntity` | `1:N` / `N:1` | `@OneToMany` / `@ManyToOne` | `pilotos.equipe_id → equipes.id` | `EquipeEntity.java`, `PilotoEntity.java` |
| 4 | `CircuitoEntity` ↔ `CalibracaoPitEntity` | `1:1` | `@OneToOne` | `calibracoes_pit.circuito_id → circuitos.id` (UNIQUE) | `CircuitoEntity.java`, `CalibracaoPitEntity.java` |
| 5 | `CorridaSimuladaEntity` → `Usuario` | `N:1` | `@ManyToOne` | `corridas_simuladas.usuario_id → usuarios.id` | `CorridaSimuladaEntity.java` |
| 6 | `CircuitoEntity` ↔ `CorridaSimuladaEntity` | `1:N` / `N:1` | `@OneToMany` / `@ManyToOne` | `corridas_simuladas.circuito_id → circuitos.id` | `CircuitoEntity.java`, `CorridaSimuladaEntity.java` |
| 7 | `CorridaSimuladaEntity` → `PilotoEntity` (`pilotoAlvo`) | `N:1` | `@ManyToOne` | `corridas_simuladas.piloto_alvo_id → pilotos.id` | `CorridaSimuladaEntity.java` |
| 8 | `CorridaSimuladaEntity` → `PilotoEntity` (`pilotoRival`) | `N:1` | `@ManyToOne` | `corridas_simuladas.piloto_rival_id → pilotos.id` | `CorridaSimuladaEntity.java` |
| 9 | `CorridaSimuladaEntity` ↔ `ParadaBoxEntity` | `1:N` / `N:1` | `@OneToMany` / `@ManyToOne` | `paradas_box.corrida_id → corridas_simuladas.id` | `CorridaSimuladaEntity.java`, `ParadaBoxEntity.java` |
| 10 | `ParadaBoxEntity` → `PilotoEntity` | `N:1` | `@ManyToOne` | `paradas_box.piloto_id → pilotos.id` | `ParadaBoxEntity.java` |
| 11 | `CorridaSimuladaEntity` ↔ `RecomendacaoEstrategiaEntity` | `1:N` / `N:1` | `@OneToMany` / `@ManyToOne` | `recomendacoes_estrategia.corrida_id → corridas_simuladas.id` | `CorridaSimuladaEntity.java`, `RecomendacaoEstrategiaEntity.java` |

---

## 3. Núcleo de Domínio POO (GoF State, GoF Strategy e Arquitetura em Camadas)

```mermaid
classDiagram
    direction TB

    class Session {
        -CircuitProfile circuit
        -SessionState currentState
        +changeState(SessionState) void
        +transitionTo(FlagStatus) void
        +getPitLaneLossSeconds() double
        +getPitLaneLossMillis() long
    }

    class SessionState {
        <<interface>>
        +getPitLaneLossSeconds() double
        +getPitLaneLossMillis() long
        +getFlagStatus() FlagStatus
        +getFuelBurnMultiplier() double
        +getLapPaceMultiplier() double
        +getTireWearMultiplier() double
        +isRaceProgressing() boolean
        +isDrsAllowed() boolean
    }

    class AbstractSessionState {
        <<abstract>>
        -long pitLaneLossMillis
        +addPitLaneLossTo(double) double
    }

    class GreenFlagState
    class VirtualSafetyCarState
    class SafetyCarState
    class RedFlagState

    class TireDegradationStrategy {
        <<interface>>
        +getCompound() TireCompound
        +calculateLapDegradationSeconds(int, double) double
        +calculateLapDeltaSeconds(int, double, boolean) double
        +isAtOrPastCliff(int) boolean
    }

    class AbstractTireDegradationStrategy {
        <<abstract>>
    }

    class SoftCompoundStrategy
    class MediumCompoundStrategy
    class HardCompoundStrategy

    class RaceSimulationEngine {
        -Session session
        -RaceStrategyOptimizer optimizer
        +stepLap() RaceSnapshot
        +changeFlag(FlagStatus) RaceSnapshot
        +queuePitStop(int, TireCompound) RaceSnapshot
        +reset() RaceSnapshot
    }

    class RaceStrategyOptimizer {
        +optimize(...) StrategyRecommendation
    }

    class SimulacaoPersistenciaIController {
        <<interface>>
        +salvar(RaceSnapshot, String) ResumoCorridaSalva
        +listarHistorico() List
        +excluir(Long) void
    }

    class SimulacaoPersistenciaIService {
        <<interface>>
        +sincronizarCatalogoBase() void
        +salvarSnapshot(RaceSnapshot, String) ResumoCorridaSalva
        +listarHistorico() List
        +excluirCorrida(Long) void
    }

    SessionState <|.. AbstractSessionState
    AbstractSessionState <|-- GreenFlagState
    AbstractSessionState <|-- VirtualSafetyCarState
    AbstractSessionState <|-- SafetyCarState
    AbstractSessionState <|-- RedFlagState
    Session --> SessionState : delega estado atual

    TireDegradationStrategy <|.. AbstractTireDegradationStrategy
    AbstractTireDegradationStrategy <|-- SoftCompoundStrategy
    AbstractTireDegradationStrategy <|-- MediumCompoundStrategy
    AbstractTireDegradationStrategy <|-- HardCompoundStrategy

    RaceSimulationEngine --> Session
    RaceSimulationEngine --> RaceStrategyOptimizer
    RaceStrategyOptimizer ..> TireDegradationStrategy : calcula BR-STR-03
    SimulacaoPersistenciaController ..|> SimulacaoPersistenciaIController
    SimulacaoPersistenciaController --> SimulacaoPersistenciaIService
    SimulacaoPersistenciaService ..|> SimulacaoPersistenciaIService
```
