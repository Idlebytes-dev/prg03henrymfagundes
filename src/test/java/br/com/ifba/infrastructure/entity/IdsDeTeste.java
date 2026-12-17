package br.com.ifba.infrastructure.entity;

/** Simula a atribuição do ID pelo Hibernate nos testes sem banco. */
public final class IdsDeTeste {
    private IdsDeTeste() {
    }

    public static void atribuir(PersistenceEntity entidade, long id) {
        try {
            var campo = PersistenceEntity.class.getDeclaredField("id");
            campo.setAccessible(true);
            campo.set(entidade, id);
        } catch (ReflectiveOperationException erro) {
            throw new AssertionError("Não foi possível simular o ID gerado", erro);
        }
    }
}
