package br.com.ifba.usuario.repository;

import br.com.ifba.ApexOptimaApplication;
import br.com.ifba.infrastructure.exception.RegraNegocioException;
import br.com.ifba.usuario.dto.DadosUsuario;
import br.com.ifba.usuario.entity.Perfil;
import br.com.ifba.usuario.entity.Status;
import br.com.ifba.usuario.entity.Usuario;
import br.com.ifba.usuario.service.UsuarioIService;
import java.sql.DriverManager;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SpringDataRepositoryIT {
    private final String esquema = "atividade23_" + UUID.randomUUID().toString().replace("-", "");
    private final String url = Objects.requireNonNull(System.getenv("APEXOPTIMA_TEST_JDBC_URL"));
    private final String usuario = Objects.requireNonNull(System.getenv("APEXOPTIMA_TEST_DB_USER"));
    private final String senha = System.getenv().getOrDefault("APEXOPTIMA_TEST_DB_PASSWORD", "");
    private ConfigurableApplicationContext contexto;

    @BeforeAll
    void iniciarEmSchemaIsolado() throws Exception {
        executarSql("CREATE SCHEMA " + esquema);
        String urlTeste = url + (url.contains("?") ? "&" : "?") + "currentSchema=" + esquema;
        contexto = new SpringApplicationBuilder(ApexOptimaApplication.class)
                .web(WebApplicationType.NONE)
                .run("--spring.datasource.url=" + urlTeste, "--spring.datasource.username=" + usuario,
                        "--spring.datasource.password=" + senha, "--spring.jpa.show-sql=false");
    }

    @AfterAll
    void fechar() throws Exception {
        try {
            if (contexto != null) contexto.close();
        } finally {
            executarSql("DROP SCHEMA IF EXISTS " + esquema + " CASCADE");
        }
    }

    private void executarSql(String sql) throws Exception {
        try (var conexao = DriverManager.getConnection(url, usuario, senha);
             var comando = conexao.createStatement()) {
            comando.execute(sql);
        }
    }

    private DadosUsuario cadastro(String nome, String login) {
        return new DadosUsuario(nome, "52998224725", "Outro", "01/01/2000", "1234",
                "piloto@example.com", login, "abc", "abc", Status.ATIVO);
    }

    @Test
    void verificaExistenciaPorLoginAoCadastrarERenomear() {
        var repositorio = contexto.getBean(UsuarioRepository.class);
        var service = contexto.getBean(UsuarioIService.class);
        var dados = cadastro("Maria", "maria");
        assertFalse(repositorio.existsByLogin("maria"));
        var maria = service.cadastrar(dados);
        assertTrue(repositorio.existsByLogin("maria"));
        assertThrows(RegraNegocioException.class, () -> service.cadastrar(cadastro("Outra", " maria ")));
        service.atualizar(maria.getId(), dados);
        var ana = service.cadastrar(cadastro("Ana", "ana"));
        assertThrows(RegraNegocioException.class, () -> service.atualizar(ana.getId(), dados));
        service.excluir(maria.getId());
        assertFalse(repositorio.existsByLogin("maria"));
    }

    @Test
    void buscaEmNomeOuLoginSemDistinguirCaixaEOrdenaPorId() {
        var service = contexto.getBean(UsuarioIService.class);
        var porLogin = service.cadastrar(cadastro("Zélia", "box_norte"));
        var porNome = service.cadastrar(cadastro("Box Sul", "sul"));
        service.cadastrar(cadastro("Oficina", "oficina"));
        assertEquals(List.of(porLogin.getId(), porNome.getId()), service.listar("BoX")
                .stream().map(Usuario::getId).toList());
        assertEquals(List.of(porLogin), service.listar("_"));
        assertTrue(service.listar("%").isEmpty());
    }

    @Test
    void gravaCredenciaisComSaltEMantemAcessoDeContasAnteriores() throws Exception {
        var service = contexto.getBean(UsuarioIService.class);
        var primeira = service.cadastrar(cadastro("Piloto A", "pilotoalfa"));
        var segunda = service.cadastrar(cadastro("Piloto B", "pilotobeta"));
        var fonte = contexto.getBean(javax.sql.DataSource.class);
        try (var conexao = fonte.getConnection()) {
            try (var consulta = conexao.prepareStatement("SELECT senha FROM usuarios WHERE id IN (?, ?) ORDER BY id")) {
                consulta.setLong(1, primeira.getId());
                consulta.setLong(2, segunda.getId());
                try (var linhas = consulta.executeQuery()) {
                    assertTrue(linhas.next());
                    String hash = linhas.getString(1);
                    assertTrue(hash.startsWith("{pbkdf2}"));
                    assertTrue(linhas.next());
                    assertNotEquals(hash, linhas.getString(1));
                }
            }
            try (var gravar = conexao.prepareStatement("UPDATE usuarios SET senha = ? WHERE id = ?")) {
                gravar.setString(1, "legada");
                gravar.setLong(2, primeira.getId());
                assertEquals(1, gravar.executeUpdate());
            }
        }
        assertTrue(service.autenticar("pilotoalfa", "legada"));
        assertTrue(service.autenticar("pilotobeta", "abc"));
        assertFalse(service.autenticar("pilotobeta", "incorreta"));
    }

    @Test
    void persisteEditaEExcluiPerfilPeloRepositorioGerado() {
        var perfis = contexto.getBean(PerfilRepository.class);
        var perfil = perfis.save(new Perfil("Estratégia", "Equipe"));
        assertEquals(perfil.getId(), perfis.findByNome("Estratégia").getId());
        perfil.setDescricao("Equipe técnica");
        perfis.update(perfil);
        assertEquals("Equipe técnica", perfis.findById(perfil.getId()).getDescricao());
        assertEquals(perfil.getId(), perfis.findAll().getFirst().getId());
        perfis.delete(perfil);
        assertNull(perfis.findById(perfil.getId()));
    }
}
