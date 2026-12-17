package br.com.ifba.simulacao.persistence.service;

import br.com.ifba.simulacao.modelo.RaceSnapshot;
import br.com.ifba.simulacao.persistence.dto.ResumoCorridaSalva;
import java.util.List;

/** Contrato da camada de serviço para persistência das simulações e relacionamentos JPA. */
public interface SimulacaoPersistenciaIService {
    void sincronizarCatalogoBase();

    ResumoCorridaSalva salvarSnapshot(RaceSnapshot snapshot, String loginUsuario);

    List<ResumoCorridaSalva> listarHistorico();

    void excluirCorrida(Long id);
}
