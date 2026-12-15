package com.sistema.odontologico.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * O {@code ddl-auto=update} cria o que falta, mas nunca remove nada. Restrições que o modelo abandonou
 * continuariam valendo em bancos criados por versões anteriores; aqui elas são removidas (de forma
 * idempotente) logo depois que o Hibernate atualiza o esquema.
 */
@Component
public class LimpezaDeEsquemaLegado implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LimpezaDeEsquemaLegado.class);

    /** Restrições abandonadas, no formato {tabela, restrição}. */
    private static final List<String[]> RESTRICOES_REMOVIDAS = List.<String[]>of(
            // Antes cada consultório tinha um único dentista; agora vários entram por convite
            new String[]{"dentist", "uk_dentist_consultorio"},
            // O tipo era um enum (o Hibernate gerava um CHECK com os cinco valores); agora é o código do catálogo
            new String[]{"consulta", "consulta_tipo_check"}
    );

    /**
     * Convites revogados passaram a ser apagados de vez: remove os que ficaram marcados e a coluna `revogado`.
     * Só age se a coluna ainda existir.
     */
    private static final String REMOVER_COLUNA_REVOGADO = """
            DO $$
            BEGIN
                IF EXISTS (SELECT 1 FROM information_schema.columns
                           WHERE table_schema = current_schema() AND table_name = 'convite' AND column_name = 'revogado') THEN
                    DELETE FROM convite WHERE revogado;
                    ALTER TABLE convite DROP COLUMN revogado;
                END IF;
            END $$
            """;

    private final JdbcTemplate jdbc;

    public LimpezaDeEsquemaLegado(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (String[] item : RESTRICOES_REMOVIDAS) {
            // Nomes fixos do código (nunca entrada de usuário), então concatenar é seguro
            jdbc.execute("ALTER TABLE IF EXISTS " + item[0] + " DROP CONSTRAINT IF EXISTS " + item[1]);
            log.debug("Restrição legada {}.{} removida (se existia).", item[0], item[1]);
        }
        jdbc.execute(REMOVER_COLUNA_REVOGADO);
    }
}
