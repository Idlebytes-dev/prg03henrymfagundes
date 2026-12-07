package br.com.ifba.usuario.repository;

import br.com.ifba.usuario.dao.PerfilIDao;
import br.com.ifba.usuario.entity.Perfil;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface PerfilRepository extends Repository<Perfil, Long>, PerfilIDao {
    @Override
    @Query("select p from Perfil p order by p.id")
    List<Perfil> findAll();

    @Override
    default Perfil update(Perfil perfil) {
        return save(perfil);
    }
}
