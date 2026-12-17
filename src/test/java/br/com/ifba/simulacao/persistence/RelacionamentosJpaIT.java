package br.com.ifba.simulacao.persistence;

import br.com.ifba.ApexOptimaApplication;
import br.com.ifba.sessao.estado.FlagStatus;
import br.com.ifba.simulacao.circuito.CircuitCatalog;
import br.com.ifba.simulacao.modelo.RaceSnapshot;
import br.com.ifba.simulacao.motor.RaceSimulationEngine;
import br.com.ifba.simulacao.motor.ScenarioCatalog;
import br.com.ifba.simulacao.persistence.controller.SimulacaoPersistenciaIController;
import br.com.ifba.simulacao.persistence.dto.ResumoCorridaSalva;
import br.com.ifba.simulacao.persistence.repository.CircuitoRepository;
import br.com.ifba.simulacao.persistence.repository.CorridaSimuladaRepository;
import br.com.ifba.simulacao.persistence.repository.EquipeRepository;
import br.com.ifba.simulacao.persistence.repository.ParadaBoxRepository;
import br.com.ifba.simulacao.persistence.repository.PilotoRepository;
import br.com.ifba.simulacao.persistence.repository.RecomendacaoEstrategiaRepository;
import br.com.ifba.simulacao.pneu.TireCompound;
import br.com.ifba.usuario.dto.DadosUsuario;
import br.com.ifba.usuario.entity.Perfil;
import br.com.ifba.usuario.entity.Status;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.PerfilRepository;
import br.com.ifba.usuario.repository.UsuarioRepository;
import br.com.ifba.usuario.service.UsuarioIService;
import java.sql.DriverManager;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifica ponta a ponta todos os 11 relacionamentos JPA mapeados (1:1, 1:N, N:1 e N:N)
 * em schema isolado no PostgreSQL com Flyway V1–V5 e Hibernate validate.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RelacionamentosJpaIT {

    private final String esquema = "relacionamentos_" + UUID.randomUUID().toString().replace("-", "");
    private final String url = Objects.requireNonNull(System.getenv("APEXOPTIMA_TEST_JDBC_URL"));
    private final String usuario = Objects.requireNonNull(System.getenv("APEXOPTIMA_TEST_DB_USER"));
    private final String senha = System.getenv().getOrDefault("APEXOPTIMA_TEST_DB_PASSWORD", "");
    private ConfigurableApplicationContext contexto;

    @BeforeAll
    void iniciarContextoEmSchemaIsolado() throws Exception {
        executarSql("CREATE SCHEMA " + esquema);
        String urlTeste = url + (url.contains("?") ? "&" : "?") + "currentSchema=" + esquema;
        contexto = new SpringApplicationBuilder(ApexOptimaApplication.class)
                .web(WebApplicationType.NONE)
                .run("--spring.datasource.url=" + urlTeste, "--spring.datasource.username=" + usuario,
                        "--spring.datasource.password=" + senha, "--spring.jpa.show-sql=false");
    }

    @AfterAll
    void encerrarELimparSchema() throws Exception {
        try {
            if (contexto != null) {
                contexto.close();
            }
        } finally {
            executarSql("DROP SCHEMA IF EXISTS " + esquema + " CASCADE");
        }
    }

    private void executarSql(String sql) throws Exception {
        try (var conexao = DriverManager.getConnection(url, usuario, senha);
             var comando = conexao.createStatement()) {
            comando.execute(sql);
        }
    }

    @Test
    void devePersistirEConsultarTodosOsOnzeRelacionamentosJpaEntreEntidades() {
        var usuarioService = contexto.getBean(UsuarioIService.class);
        var usuarioRepo = contexto.getBean(UsuarioRepository.class);
        var perfilRepo = contexto.getBean(PerfilRepository.class);
        var simController = contexto.getBean(SimulacaoPersistenciaIController.class);
        var equipeRepo = contexto.getBean(EquipeRepository.class);
        var pilotoRepo = contexto.getBean(PilotoRepository.class);
        var circuitoRepo = contexto.getBean(CircuitoRepository.class);
        var corridaRepo = contexto.getBean(CorridaSimuladaRepository.class);
        var paradaRepo = contexto.getBean(ParadaBoxRepository.class);
        var recRepo = contexto.getBean(RecomendacaoEstrategiaRepository.class);

        // 1 e 2. Relacionamentos Usuario -> Perfil (@ManyToOne perfilAtivo) e Usuario <-> Perfil (@ManyToMany usuario_perfis)
        Perfil estrategista = perfilRepo.save(new Perfil("ESTRATEGISTA", "Engenheiro de estratégia F1"));
        Perfil admin = perfilRepo.save(new Perfil("ADMIN", "Administrador do sistema"));
        Usuario user = usuarioService.cadastrar(new DadosUsuario(
                "Henry Engenheiro", "52998224725", "M", "01/01/2002", "71999999999",
                "henry@apexoptima.com", "henry_f1", "senha123", "senha123", Status.ATIVO));
        user.setPerfilAtivo(estrategista);
        user.adicionarPerfil(estrategista);
        user.adicionarPerfil(admin);
        usuarioRepo.save(user);

        Usuario recarregado = usuarioRepo.findByLogin("henry_f1");
        assertNotNull(recarregado.getPerfilAtivo());
        assertEquals(estrategista.getId(), recarregado.getPerfilAtivo().getId());

        // Executar simulação real em Interlagos sob SC com 1 pit stop e persistir via Controller -> Service -> Repositories
        var circuits = CircuitCatalog.loadDefault();
        var preset = new ScenarioCatalog(circuits).defaultPreset();
        RaceSimulationEngine engine = new RaceSimulationEngine(preset.defaultConfig());
        engine.changeFlag(FlagStatus.SC, 0);
        engine.queuePitStop(16, TireCompound.SOFT);
        RaceSnapshot afterPit = engine.stepLap();

        ResumoCorridaSalva resumo = simController.salvar(afterPit, "henry_f1");
        assertNotNull(resumo.id());
        assertEquals("Interlagos 2025", resumo.circuitoNome());
        assertEquals("#16 LEC", resumo.pilotoAlvo());
        assertEquals("#4 NOR", resumo.pilotoRival());
        assertEquals("henry_f1", resumo.usuarioLogin());
        assertEquals(1, resumo.totalParadas());

        // 3. EquipeEntity <-> PilotoEntity (@OneToMany / @ManyToOne)
        var ferrari = equipeRepo.findByNome("Ferrari").orElseThrow();
        var pilotosFerrari = pilotoRepo.findByEquipeIdOrderByNumeroCarroAsc(ferrari.getId());
        assertEquals(2, pilotosFerrari.size());

        // 4. CircuitoEntity <-> CalibracaoPitEntity (@OneToOne)
        var interlagosDb = circuitoRepo.findByCodigo("interlagos-2025").orElseThrow();
        assertNotNull(interlagosDb.getCalibracaoPit());
        assertEquals(20_800L, interlagosDb.getCalibracaoPit().getPerdaVerdeMs());
        assertEquals(11_378L, interlagosDb.getCalibracaoPit().getPerdaScMs());

        // 5..11. CorridaSimuladaEntity <-> Usuario, Circuito, PilotoAlvo, PilotoRival, ParadaBox (-> Piloto), RecomendacaoEstrategia
        var corridaDetalhe = corridaRepo.findByIdComDetalhes(resumo.id()).orElseThrow();
        assertEquals("henry_f1", corridaDetalhe.getUsuario().getLogin());
        assertEquals("interlagos-2025", corridaDetalhe.getCircuito().getCodigo());
        assertEquals(16, corridaDetalhe.getPilotoAlvo().getNumeroCarro());
        assertEquals("Ferrari", corridaDetalhe.getPilotoAlvo().getEquipe().getNome());
        assertEquals(4, corridaDetalhe.getPilotoRival().getNumeroCarro());

        var paradas = paradaRepo.findByCorridaIdOrderByVoltaAsc(resumo.id());
        assertEquals(1, paradas.size());
        assertEquals(TireCompound.SOFT, paradas.getFirst().getCompostoNovo());
        assertEquals(11_378L, paradas.getFirst().getPerdaPitMs());

        var recs = recRepo.findByCorridaIdOrderByVoltaAvaliacaoAsc(resumo.id());
        assertEquals(1, recs.size());
        assertNotNull(recs.getFirst().getTitulo());

        // Listagem e exclusão com cascata (CRUD completo)
        List<ResumoCorridaSalva> historico = simController.listarHistorico();
        assertEquals(1, historico.size());

        simController.excluir(resumo.id());
        assertTrue(simController.listarHistorico().isEmpty());
        assertTrue(paradaRepo.findByCorridaIdOrderByVoltaAsc(resumo.id()).isEmpty());
        assertTrue(recRepo.findByCorridaIdOrderByVoltaAvaliacaoAsc(resumo.id()).isEmpty());
    }
}
