package br.com.ifba.usuario.dao;

import br.com.ifba.usuario.entity.Usuario;
import java.util.List;

public interface UsuarioIDao {
    Usuario save(Usuario entidade);
    void delete(Usuario entidade);
    Usuario findById(Long id);
    List<Usuario> findAll();
    Usuario update(Usuario entidade);

    Usuario findByLogin(String login);
    default boolean existsByLogin(String login) {
        return findByLogin(login) != null;
    }

    List<Usuario> findByNomeOuLogin(String termo);
}
