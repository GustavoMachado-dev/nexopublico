package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.VotingBehavior;
import br.dev.gfmachado.nexopublico.core.model.CaucusVotingGuidance;
import br.dev.gfmachado.nexopublico.core.model.RollCallVote;
import br.dev.gfmachado.nexopublico.core.port.ActivitySummaryPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Implements {@link br.dev.gfmachado.nexopublico.core.port.ActivitySummaryPort}: reads roll-call votes and
 * guidance and writes the yearly attendance, loyalty and output summaries.
 */
@Component
public class ActivitySummaryAdapter implements ActivitySummaryPort {

    /** Id of the Plenary in the Chamber. */
    static final int PLENARY = 180;

    private final JdbcClient jdbc;

    public ActivitySummaryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RollCallVote> rollCallVotes(int year) {
        return jdbc.sql("""
                        SELECT v.votacao_id, v.deputado_id, v.partido_id, p.sigla, ov.nome, o.id_camara = :plenario
                          FROM core.votacao vt
                          JOIN core.voto v        ON v.votacao_id = vt.id AND v.legislatura_id = vt.legislatura_id
                          JOIN core.opcao_voto ov ON ov.id = v.opcao_voto_id
                          JOIN core.orgao o       ON o.id = vt.orgao_id
                          LEFT JOIN core.partido p ON p.id = v.partido_id
                         WHERE vt.nominal AND vt.data >= make_date(:ano, 1, 1) AND vt.data < make_date(:ano + 1, 1, 1)
                        """)
                .param("ano", year)
                .param("plenario", PLENARY)
                .query((rs, i) -> new RollCallVote(rs.getInt(1), rs.getInt(2), (Integer) rs.getObject(3),
                        rs.getString(4), rs.getString(5), rs.getBoolean(6)))
                .list();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CaucusVotingGuidance> plenaryGuidances(int year) {
        return jdbc.sql("""
                        SELECT ori.votacao_id, ori.sigla, ov.nome
                          FROM core.orientacao ori
                          JOIN core.votacao vt    ON vt.id = ori.votacao_id
                          JOIN core.orgao o       ON o.id = vt.orgao_id AND o.id_camara = :plenario
                          JOIN core.opcao_voto ov ON ov.id = ori.opcao_voto_id
                         WHERE vt.nominal AND vt.data >= make_date(:ano, 1, 1) AND vt.data < make_date(:ano + 1, 1, 1)
                        """)
                .param("ano", year)
                .param("plenario", PLENARY)
                .query((rs, i) -> new CaucusVotingGuidance(rs.getInt(1), rs.getString(2), rs.getString(3)))
                .list();
    }

    @Override
    @Transactional(timeout = 600)
    public void persistBehavior(int year, VotingBehavior c) {
        int term = termOfYear(year);

        jdbc.sql("""
                UPDATE leitura.resumo_deputado
                   SET votos_com_orientacao_partido = 0, votos_fieis_ao_partido = 0,
                       votos_com_orientacao_governo = 0, votos_alinhados_ao_governo = 0, calculado_em = now()
                 WHERE ano = :ano
                """).param("ano", year).update();
        for (VotingBehavior.Deputy d : c.deputies()) {
            jdbc.sql("""
                    INSERT INTO leitura.resumo_deputado (deputado_id, ano, legislatura_id, votos_com_orientacao_partido,
                                                         votos_fieis_ao_partido, votos_com_orientacao_governo,
                                                         votos_alinhados_ao_governo)
                    VALUES (:deputado, :ano, :legislatura, :op, :fieis, :og, :alinhados)
                    ON CONFLICT (deputado_id, ano) DO UPDATE SET
                           votos_com_orientacao_partido = EXCLUDED.votos_com_orientacao_partido,
                           votos_fieis_ao_partido       = EXCLUDED.votos_fieis_ao_partido,
                           votos_com_orientacao_governo = EXCLUDED.votos_com_orientacao_governo,
                           votos_alinhados_ao_governo   = EXCLUDED.votos_alinhados_ao_governo,
                           calculado_em = now()
                    """)
                    .param("deputado", d.deputyId()).param("ano", year).param("legislatura", term)
                    .param("op", d.withPartyGuidance()).param("fieis", d.loyalToParty())
                    .param("og", d.withGovernmentGuidance()).param("alinhados", d.governmentAligned())
                    .update();
        }

        jdbc.sql("""
                DELETE FROM leitura.votacao_partido vp USING core.votacao vt
                 WHERE vp.votacao_id = vt.id AND vt.data >= make_date(:ano, 1, 1) AND vt.data < make_date(:ano + 1, 1, 1)
                """).param("ano", year).update();
        for (VotingBehavior.PartyVoteTally p : c.scores()) {
            jdbc.sql("""
                    INSERT INTO leitura.votacao_partido (votacao_id, partido_id, sim, nao, abstencao, obstrucao,
                                                         orientacao_id)
                    VALUES (:votacao, :partido, :sim, :nao, :abst, :obst,
                            (SELECT id FROM core.opcao_voto WHERE nome = :orientacao))
                    """)
                    .param("votacao", p.votingEventId()).param("partido", p.partyId())
                    .param("sim", p.yes()).param("nao", p.no()).param("abst", p.abstention())
                    .param("obst", p.obstruction()).param("orientacao", p.guidance())
                    .update();
        }
    }

    @Override
    @Transactional(timeout = 600)
    public void recalculateAttendanceAndOutput(int year) {
        int term = termOfYear(year);
        jdbc.sql("""
                UPDATE leitura.resumo_deputado
                   SET votacoes_em_exercicio = 0, votos_registrados = 0, reunioes_como_membro = 0,
                       presencas_em_reunioes = 0, proposicoes_apresentadas = 0, proposicoes_transformadas = 0,
                       calculado_em = now()
                 WHERE ano = :ano
                """).param("ano", year).update();

        // Attendance: Plenary roll-call voting events on days when the deputy was in office.
        jdbc.sql("""
                WITH votacoes AS (
                    SELECT vt.id, vt.data, vt.legislatura_id
                      FROM core.votacao vt JOIN core.orgao o ON o.id = vt.orgao_id AND o.id_camara = :plenario
                     WHERE vt.nominal AND vt.data >= make_date(:ano, 1, 1) AND vt.data < make_date(:ano + 1, 1, 1)
                ), esperadas AS (
                    SELECT DISTINCT m.deputado_id, v.id AS votacao_id, v.legislatura_id
                      FROM votacoes v
                      JOIN core.deputado_mandato m
                        ON m.situacao = 'Exercício' AND v.data BETWEEN m.inicio AND COALESCE(m.fim, 'infinity'::date)
                ), contagem AS (
                    SELECT e.deputado_id, count(*) AS em_exercicio, count(vo.deputado_id) AS registrados
                      FROM esperadas e
                      LEFT JOIN core.voto vo ON vo.legislatura_id = e.legislatura_id AND vo.votacao_id = e.votacao_id
                                            AND vo.deputado_id = e.deputado_id
                     GROUP BY e.deputado_id
                )
                INSERT INTO leitura.resumo_deputado (deputado_id, ano, legislatura_id, votacoes_em_exercicio, votos_registrados)
                SELECT deputado_id, :ano, :legislatura, em_exercicio, registrados FROM contagem
                ON CONFLICT (deputado_id, ano) DO UPDATE SET
                       votacoes_em_exercicio = EXCLUDED.votacoes_em_exercicio,
                       votos_registrados     = EXCLUDED.votos_registrados, calculado_em = now()
                """).param("ano", year).param("legislatura", term).param("plenario", PLENARY).update();

        // Meetings held by the legislative bodies the deputy was a member of on that date.
        jdbc.sql("""
                WITH reunioes AS (
                    SELECT e.id, e.data_hora_inicio::date AS data, eo.orgao_id
                      FROM core.evento e
                      JOIN core.evento_orgao eo     ON eo.evento_id = e.id
                      JOIN core.situacao_evento se  ON se.id = e.situacao_evento_id AND se.nome LIKE 'Encerrada%'
                     WHERE e.data_hora_inicio >= make_date(:ano, 1, 1) AND e.data_hora_inicio < make_date(:ano + 1, 1, 1)
                ), esperadas AS (
                    SELECT DISTINCT m.deputado_id, r.id AS evento_id
                      FROM reunioes r
                      JOIN core.membro_orgao m ON m.orgao_id = r.orgao_id
                                              AND r.data BETWEEN m.inicio AND COALESCE(m.fim, 'infinity'::date)
                ), contagem AS (
                    SELECT e.deputado_id, count(*) AS reunioes, count(p.deputado_id) AS presencas
                      FROM esperadas e
                      LEFT JOIN core.presenca_evento p ON p.evento_id = e.evento_id AND p.deputado_id = e.deputado_id
                     GROUP BY e.deputado_id
                )
                INSERT INTO leitura.resumo_deputado (deputado_id, ano, legislatura_id, reunioes_como_membro, presencas_em_reunioes)
                SELECT deputado_id, :ano, :legislatura, reunioes, presencas FROM contagem
                ON CONFLICT (deputado_id, ano) DO UPDATE SET
                       reunioes_como_membro  = EXCLUDED.reunioes_como_membro,
                       presencas_em_reunioes = EXCLUDED.presencas_em_reunioes, calculado_em = now()
                """).param("ano", year).param("legislatura", term).update();

        // Output: legislative proposals that can become law, submitted in the year, where the deputy is proposing author.
        jdbc.sql("""
                WITH contagem AS (
                    SELECT a.deputado_id,
                           count(DISTINCT p.id) AS apresentadas,
                           count(DISTINCT p.id) FILTER (WHERE sp.nome = 'Transformado em Norma Jurídica') AS transformadas
                      FROM core.autoria a
                      JOIN core.proposicao p      ON p.id = a.proposicao_id
                      JOIN core.tipo_proposicao t ON t.id = p.tipo_proposicao_id AND t.pode_virar_norma
                      LEFT JOIN core.situacao_proposicao sp ON sp.id = p.situacao_id
                     WHERE a.deputado_id IS NOT NULL AND a.proponente
                       AND p.data_apresentacao >= make_date(:ano, 1, 1) AND p.data_apresentacao < make_date(:ano + 1, 1, 1)
                     GROUP BY a.deputado_id
                )
                INSERT INTO leitura.resumo_deputado (deputado_id, ano, legislatura_id, proposicoes_apresentadas,
                                                     proposicoes_transformadas)
                SELECT deputado_id, :ano, :legislatura, apresentadas, transformadas FROM contagem
                ON CONFLICT (deputado_id, ano) DO UPDATE SET
                       proposicoes_apresentadas  = EXCLUDED.proposicoes_apresentadas,
                       proposicoes_transformadas = EXCLUDED.proposicoes_transformadas, calculado_em = now()
                """).param("ano", year).param("legislatura", term).update();

        // The Chamber's history does not always record the end of a mandate (e.g. resignation to become a mayor): the
        // last record stays "Exercício", with no end date. With no vote and no meeting attendance in the year, the
        // deputy was not in office: the year leaves the attendance denominator instead of counting as 0%.
        jdbc.sql("""
                UPDATE leitura.resumo_deputado
                   SET votacoes_em_exercicio = 0, reunioes_como_membro = 0, calculado_em = now()
                 WHERE ano = :ano AND votacoes_em_exercicio > 0
                   AND votos_registrados = 0 AND presencas_em_reunioes = 0
                """).param("ano", year).update();
    }

    private int termOfYear(int year) {
        return jdbc.sql("SELECT id FROM core.legislatura WHERE make_date(:ano, 7, 1) BETWEEN data_inicio AND data_fim")
                .param("ano", year).query(Integer.class).optional()
                .orElseThrow(() -> new IllegalStateException("Legislatura de " + year + " não cadastrada"));
    }
}
