package br.com.ifba.simulacao.persistence.repository;

import br.com.ifba.simulacao.persistence.entity.CorridaSimuladaEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CorridaSimuladaRepository extends JpaRepository<CorridaSimuladaEntity, Long> {

    @EntityGraph(attributePaths = {"circuito", "pilotoAlvo", "pilotoRival", "usuario"})
    @Query("select c from CorridaSimuladaEntity c order by c.criadoEm desc, c.id desc")
    List<CorridaSimuladaEntity> findAllOrdenadasComRelacoes();

    @EntityGraph(attributePaths = {"circuito", "circuito.calibracaoPit", "pilotoAlvo", "pilotoAlvo.equipe",
            "pilotoRival", "usuario"})
    @Query("select c from CorridaSimuladaEntity c where c.id = :id")
    Optional<CorridaSimuladaEntity> findByIdComDetalhes(@Param("id") Long id);
}
