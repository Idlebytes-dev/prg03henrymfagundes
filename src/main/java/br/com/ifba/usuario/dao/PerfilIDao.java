package br.com.ifba.usuario.dao;

import br.com.ifba.usuario.entity.Perfil;
import java.util.List;

public interface PerfilIDao {
    Perfil save(Perfil entidade);
    void delete(Perfil entidade);
    Perfil findById(Long id);
    List<Perfil> findAll();
    Perfil update(Perfil entidade);

    Perfil findByNome(String nome);
}
