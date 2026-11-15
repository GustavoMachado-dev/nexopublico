package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.OriginsAndAccesses;
import br.dev.gfmachado.nexopublico.core.port.FileAccessPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
public class FileAccessAdapter implements FileAccessPort {

    private final JdbcClient jdbc;

    public FileAccessAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void registrar(LocalDate dia, String tipo, String detalhe) {
        jdbc.sql("""
                        INSERT INTO leitura.acessos_arquivo_dia AS a (dia, tipo, detalhe, requisicoes)
                        VALUES (:dia, :tipo, :detalhe, 1)
                        ON CONFLICT (dia, tipo, detalhe) DO UPDATE SET requisicoes = a.requisicoes + 1
                        """)
                .param("dia", dia).param("tipo", tipo).param("detalhe", detalhe)
                .update();
    }

    @Override
    public List<OriginsAndAccesses.Access> acessos(LocalDate inicio, LocalDate fim) {
        return jdbc.sql("""
                        SELECT tipo, detalhe, sum(requisicoes) FROM leitura.acessos_arquivo_dia
                         WHERE dia BETWEEN :inicio AND :fim
                         GROUP BY tipo, detalhe ORDER BY tipo, sum(requisicoes) DESC, detalhe
                        """)
                .param("inicio", inicio).param("fim", fim)
                .query((rs, i) -> new OriginsAndAccesses.Access(rs.getString(1), rs.getString(2), rs.getLong(3)))
                .list();
    }
}
