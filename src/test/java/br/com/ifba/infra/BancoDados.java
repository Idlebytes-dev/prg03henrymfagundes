package br.com.ifba.infra;

import jakarta.persistence.EntityManagerFactory;
import java.net.URL;
import java.util.List;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.hibernate.jpa.boot.spi.Bootstrap;
import org.hibernate.jpa.boot.spi.PersistenceXmlParser;

public final class BancoDados {

    private BancoDados() {
    }

    /** Aceita uma unidade JPA explícita, utilizada pelos testes com schemas isolados. */
    public static EntityManagerFactory inicializar(URL configuracao) {
        if (configuracao == null) {
            throw new IllegalStateException(
                    "Informe a URL da configuração JPA.");
        }
        var unidade = PersistenceXmlParser.create().parse(List.of(configuracao)).get("apexoptimaPU");
        if (unidade == null) {
            throw new IllegalStateException("A unidade apexoptimaPU não foi encontrada em persistence.xml.");
        }
        var propriedades = unidade.getProperties();
        String url = propriedades.getProperty("jakarta.persistence.jdbc.url");
        if (url == null || url.isBlank()) {
            throw new IllegalStateException("Configure jakarta.persistence.jdbc.url em persistence.xml.");
        }

        migrar(url, propriedades.getProperty("jakarta.persistence.jdbc.user"),
                propriedades.getProperty("jakarta.persistence.jdbc.password"));
        return Bootstrap.getEntityManagerFactoryBuilder(unidade, Map.of()).build();
    }

    private static void migrar(String url, String usuario, String senha) {
        Flyway.configure().dataSource(url, usuario, senha)
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }
}
