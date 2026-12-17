package br.com.ifba.simulacao.persistence.controller;

import br.com.ifba.simulacao.modelo.RaceSnapshot;
import br.com.ifba.simulacao.persistence.dto.ResumoCorridaSalva;
import br.com.ifba.simulacao.persistence.service.SimulacaoPersistenciaIService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;

/** Controller Spring desacoplado que media a interface Swing e o serviço de persistência. */
@Controller
@Slf4j
@RequiredArgsConstructor
public class SimulacaoPersistenciaController implements SimulacaoPersistenciaIController {

    private final SimulacaoPersistenciaIService service;

    @Override
    public ResumoCorridaSalva salvar(RaceSnapshot snapshot, String loginUsuario) {
        log.debug("Controller recebeu solicitação para salvar simulação no banco.");
        return service.salvarSnapshot(snapshot, loginUsuario);
    }

    @Override
    public List<ResumoCorridaSalva> listarHistorico() {
        return service.listarHistorico();
    }

    @Override
    public void excluir(Long id) {
        service.excluirCorrida(id);
    }
}
