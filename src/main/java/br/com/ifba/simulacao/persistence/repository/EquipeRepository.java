package br.com.ifba.simulacao.persistence.repository;

import br.com.ifba.simulacao.persistence.entity.EquipeEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EquipeRepository extends JpaRepository<EquipeEntity, Long> {
    Optional<EquipeEntity> findByNome(String nome);
}
