package br.com.ifba.simulacao.persistence.controller;

import br.com.ifba.simulacao.modelo.RaceSnapshot;
import br.com.ifba.simulacao.persistence.dto.ResumoCorridaSalva;
import java.util.List;

/** Contrato da camada de controle para operações de persistência de simulações. */
public interface SimulacaoPersistenciaIController {
    ResumoCorridaSalva salvar(RaceSnapshot snapshot, String loginUsuario);

    List<ResumoCorridaSalva> listarHistorico();

    void excluir(Long id);
}
