package br.com.ifba.usuario.repository;

import br.com.ifba.usuario.dao.UsuarioIDao;
import br.com.ifba.usuario.entity.Usuario;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface UsuarioRepository extends Repository<Usuario, Long>, UsuarioIDao {
    @Override
    boolean existsByLogin(String login);

    @Override
    @Query("select u from Usuario u order by u.id")
    List<Usuario> findAll();

    @Override
    @Query("""
            select u from Usuario u
            where locate(lower(:termo), lower(u.name)) > 0
               or locate(lower(:termo), lower(u.login)) > 0
            order by u.id
            """)
    List<Usuario> findByNomeOuLogin(@Param("termo") String termo);

    @Override
    default Usuario update(Usuario usuario) {
        return save(usuario);
    }
}
