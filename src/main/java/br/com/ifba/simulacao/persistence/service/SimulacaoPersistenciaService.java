package br.com.ifba.simulacao.persistence.service;

import br.com.ifba.infrastructure.exception.RegraNegocioException;
import br.com.ifba.simulacao.circuito.CircuitCatalog;
import br.com.ifba.simulacao.circuito.CircuitProfile;
import br.com.ifba.simulacao.modelo.CarStateSnapshot;
import br.com.ifba.simulacao.modelo.DriverProfile;
import br.com.ifba.simulacao.modelo.PitStopRecord;
import br.com.ifba.simulacao.modelo.RaceSnapshot;
import br.com.ifba.simulacao.modelo.StrategyRecommendation;
import br.com.ifba.simulacao.persistence.dto.ResumoCorridaSalva;
import br.com.ifba.simulacao.persistence.entity.CalibracaoPitEntity;
import br.com.ifba.simulacao.persistence.entity.CircuitoEntity;
import br.com.ifba.simulacao.persistence.entity.CorridaSimuladaEntity;
import br.com.ifba.simulacao.persistence.entity.EquipeEntity;
import br.com.ifba.simulacao.persistence.entity.ParadaBoxEntity;
import br.com.ifba.simulacao.persistence.entity.PilotoEntity;
import br.com.ifba.simulacao.persistence.entity.RecomendacaoEstrategiaEntity;
import br.com.ifba.simulacao.persistence.repository.CircuitoRepository;
import br.com.ifba.simulacao.persistence.repository.CorridaSimuladaRepository;
import br.com.ifba.simulacao.persistence.repository.EquipeRepository;
import br.com.ifba.simulacao.persistence.repository.PilotoRepository;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.repository.UsuarioRepository;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Serviço Spring responsável por mapear snapshots imutáveis do núcleo puro Java
 * para entidades JPA e persistir todos os relacionamentos no PostgreSQL.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class SimulacaoPersistenciaService implements SimulacaoPersistenciaIService {

    private final EquipeRepository equipes;
    private final PilotoRepository pilotos;
    private final CircuitoRepository circuitos;
    private final CorridaSimuladaRepository corridas;
    private final UsuarioRepository usuarios;

    @Override
    @Transactional
    public void sincronizarCatalogoBase() {
        for (DriverProfile driver : DriverProfile.defaultGrid()) {
            EquipeEntity equipe = equipes.findByNome(driver.teamName())
                    .orElseGet(() -> equipes.save(new EquipeEntity(driver.teamName(), driver.teamColorHex())));
            if (pilotos.findByNumeroCarro(driver.carNumber()).isEmpty()) {
                PilotoEntity piloto = new PilotoEntity(
                        driver.carNumber(), driver.code(), driver.fullName(),
                        driver.basePaceOffsetMillis(), equipe);
                equipe.adicionarPiloto(piloto);
                pilotos.save(piloto);
            }
        }

        for (CircuitProfile profile : CircuitCatalog.loadDefault().listAll()) {
            if (circuitos.findByCodigo(profile.id()).isEmpty()) {
                circuitos.save(mapCircuit(profile));
            }
        }
        log.debug("Catálogo base de circuitos, equipes e pilotos sincronizado no PostgreSQL.");
    }

    @Override
    @Transactional
    public ResumoCorridaSalva salvarSnapshot(RaceSnapshot snapshot, String loginUsuario) {
        Objects.requireNonNull(snapshot, "Snapshot da corrida é obrigatório.");
        sincronizarCatalogoBase();

        CircuitoEntity circuito = circuitos.findByCodigo(snapshot.circuit().id())
                .orElseGet(() -> circuitos.save(mapCircuit(snapshot.circuit())));
        PilotoEntity alvo = pilotos.findByNumeroCarro(snapshot.targetCarNumber())
                .orElseThrow(() -> new RegraNegocioException("Piloto alvo não cadastrado no banco."));
        PilotoEntity rival = pilotos.findByNumeroCarro(snapshot.rivalCarNumber())
                .orElseThrow(() -> new RegraNegocioException("Piloto rival não cadastrado no banco."));
        Usuario usuario = (loginUsuario != null && !loginUsuario.isBlank())
                ? usuarios.findByLogin(loginUsuario.trim())
                : null;

        CorridaSimuladaEntity corrida = new CorridaSimuladaEntity();
        corrida.setCenarioId(snapshot.scenarioId());
        corrida.setCenarioNome(snapshot.scenarioName());
        corrida.setVoltasConcluidas(snapshot.completedLaps());
        corrida.setTotalVoltas(snapshot.totalLaps());
        corrida.setBandeiraFinal(snapshot.flagStatus());
        corrida.setFinalizada(snapshot.finished());
        corrida.setUsuario(usuario);
        corrida.setCircuito(circuito);
        corrida.setPilotoAlvo(alvo);
        corrida.setPilotoRival(rival);

        // Registrar todas as paradas nos boxes concluídas durante a simulação
        for (CarStateSnapshot car : snapshot.cars()) {
            if (car.pitHistory().isEmpty()) {
                continue;
            }
            PilotoEntity piloto = pilotos.findByNumeroCarro(car.carNumber()).orElse(null);
            if (piloto == null) {
                continue;
            }
            for (PitStopRecord pit : car.pitHistory()) {
                ParadaBoxEntity parada = new ParadaBoxEntity();
                parada.setPiloto(piloto);
                parada.setVolta(pit.lap());
                parada.setCompostoAnterior(pit.fromCompound());
                parada.setCompostoNovo(pit.toCompound());
                parada.setBandeiraParada(pit.flagAtStop());
                parada.setPerdaPitMs(pit.pitLossMillis());
                parada.setPosicaoAntes(pit.positionBefore());
                parada.setPosicaoDepois(pit.positionAfter());
                corrida.adicionarParada(parada);
            }
        }

        // Registrar a recomendação estratégica ativa
        StrategyRecommendation rec = snapshot.recommendation();
        RecomendacaoEstrategiaEntity recEntity = new RecomendacaoEstrategiaEntity();
        recEntity.setVoltaAvaliacao(snapshot.currentLapNumber());
        recEntity.setTipoChamada(rec.callType());
        recEntity.setTitulo(truncate(rec.headlinePtBr(), 160));
        recEntity.setCompostoRecomendado(rec.recommendedCompound());
        recEntity.setVoltaPitRecomendada(rec.recommendedPitLap());
        recEntity.setGanhoEsperadoMs(rec.expectedGainMillis());
        recEntity.setNivelRisco(rec.riskLevel());
        recEntity.setExplicacao(truncate(rec.explanationPtBr(), 500));
        corrida.adicionarRecomendacao(recEntity);

        CorridaSimuladaEntity salva = corridas.save(corrida);
        log.info("Corrida simulada persistida com ID {} (circuito={}, paradas={}, usuario={})",
                salva.getId(), circuito.getCodigo(), salva.getParadas().size(),
                usuario != null ? usuario.getLogin() : "anônimo");
        return toResumo(salva);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResumoCorridaSalva> listarHistorico() {
        return corridas.findAllOrdenadasComRelacoes().stream()
                .map(this::toResumo)
                .toList();
    }

    @Override
    @Transactional
    public void excluirCorrida(Long id) {
        if (id == null || !corridas.existsById(id)) {
            throw new RegraNegocioException("Simulação não encontrada para exclusão.");
        }
        corridas.deleteById(id);
        log.info("Corrida simulada ID {} excluída do histórico.", id);
    }

    private CircuitoEntity mapCircuit(CircuitProfile profile) {
        CircuitoEntity entity = new CircuitoEntity();
        entity.setCodigo(profile.id());
        entity.setNome(profile.name());
        entity.setNomeOficial(profile.officialCircuitName());
        entity.setPais(profile.country());
        entity.setTemporada(profile.season());
        entity.setTotalVoltas(profile.totalLaps());
        entity.setExtensaoMeters(profile.lapDistanceMeters());
        entity.setTempoVoltaBaseMs(profile.baseLapTimeMillis());
        entity.setFatorAbrasividade(profile.abrasivenessFactor());
        entity.setTemperaturaPistaC(profile.trackTempCelsius());
        entity.setConsumoBaseKg(profile.baseFuelBurnPerLapKg());

        CalibracaoPitEntity calib = new CalibracaoPitEntity();
        calib.setPerdaVerdeMs(profile.greenPitLossMillis());
        calib.setPerdaVscMs(profile.vscPitLossMillis());
        calib.setPerdaScMs(profile.scPitLossMillis());
        calib.setServicoBaselineMs(profile.baselineServiceMillis());
        calib.setProvenienciaVerde(profile.greenProvenance());
        calib.setProvenienciaVsc(profile.vscProvenance());
        calib.setProvenienciaSc(profile.scProvenance());
        calib.setNotaFonteVerde(truncate(profile.greenSourceNote(), 255));
        calib.setNotaFonteNeutralizada(truncate(profile.neutralizedSourceNote(), 255));
        entity.definirCalibracaoPit(calib);
        return entity;
    }

    private ResumoCorridaSalva toResumo(CorridaSimuladaEntity c) {
        String chamada = c.getRecomendacoes().isEmpty()
                ? "—"
                : c.getRecomendacoes().getFirst().getTitulo();
        long ganho = c.getRecomendacoes().isEmpty()
                ? 0L
                : c.getRecomendacoes().getFirst().getGanhoEsperadoMs();
        return new ResumoCorridaSalva(
                c.getId(),
                c.getCenarioNome(),
                c.getCircuito().getNome() + " " + c.getCircuito().getTemporada(),
                "#" + c.getPilotoAlvo().getNumeroCarro() + " " + c.getPilotoAlvo().getCodigo(),
                "#" + c.getPilotoRival().getNumeroCarro() + " " + c.getPilotoRival().getCodigo(),
                c.getUsuario() != null ? c.getUsuario().getLogin() : "Offline",
                c.getVoltasConcluidas(),
                c.getTotalVoltas(),
                c.getBandeiraFinal(),
                chamada,
                ganho,
                c.getParadas().size(),
                c.getCriadoEm()
        );
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
