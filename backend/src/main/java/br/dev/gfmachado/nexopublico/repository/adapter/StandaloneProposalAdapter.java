package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.CompleteProposal;
import br.dev.gfmachado.nexopublico.core.port.StandaloneProposalPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Grava uma proposição vinda da API. Mesmas regras das cargas em massa (resources/carga/proposicoes*.sql):
 * domínios criados quando faltam, referências resolvidas pelo id da Câmara, filhos substituídos.
 */
@Component
public class StandaloneProposalAdapter implements StandaloneProposalPort {

    private final JdbcClient jdbc;

    public StandaloneProposalAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void persist(CompleteProposal p, int cargaId) {
        jdbc.sql("""
                INSERT INTO core.tipo_proposicao (cod_camara, sigla, nome, pode_virar_norma)
                VALUES (:cod, :sigla, :nome, CAST(:sigla AS text) IN ('PL', 'PLP', 'PEC', 'MPV', 'PDL'))
                ON CONFLICT (cod_camara) DO NOTHING
                """).param("cod", p.codTipo()).param("sigla", p.siglaTipo())
                .param("nome", p.descricaoTipo() == null ? p.siglaTipo() : p.descricaoTipo()).update();

        CompleteProposal.Status s = p.status();
        if (s != null && s.codSituacao() != null) situacao(s.codSituacao(), s.descricaoSituacao());

        jdbc.sql("""
                INSERT INTO core.proposicao (id_camara, tipo_proposicao_id, numero, ano, ementa, keywords, data_apresentacao,
                                             situacao_id, orgao_atual_id, ultima_tramitacao_em, url_inteiro_teor,
                                             relator_atual_id, regime, despacho_atual, proposicao_principal_id, carga_id)
                SELECT :id, (SELECT id FROM core.tipo_proposicao WHERE cod_camara = :codTipo), :numero, :ano, :ementa,
                       :keywords, :apresentacao,
                       (SELECT id FROM core.situacao_proposicao WHERE cod_camara = CAST(:codSituacao AS integer)),
                       (SELECT id FROM core.orgao WHERE id_camara = CAST(:orgao AS integer)),
                       CAST(:ultima AS timestamp), :url,
                       (SELECT id FROM core.deputado WHERE id_camara = CAST(:relator AS integer)),
                       :regime, :despacho,
                       (SELECT id FROM core.proposicao WHERE id_camara = CAST(:principal AS integer)), :carga
                ON CONFLICT (id_camara) DO UPDATE SET
                       ementa = EXCLUDED.ementa, keywords = EXCLUDED.keywords, situacao_id = EXCLUDED.situacao_id,
                       orgao_atual_id = EXCLUDED.orgao_atual_id, ultima_tramitacao_em = EXCLUDED.ultima_tramitacao_em,
                       url_inteiro_teor = EXCLUDED.url_inteiro_teor, relator_atual_id = EXCLUDED.relator_atual_id,
                       regime = EXCLUDED.regime, despacho_atual = EXCLUDED.despacho_atual,
                       proposicao_principal_id = EXCLUDED.proposicao_principal_id, carga_id = EXCLUDED.carga_id,
                       atualizado_em = now()
                """)
                .param("id", p.idCamara()).param("codTipo", p.codTipo()).param("numero", p.numero())
                .param("ano", p.ano()).param("ementa", p.ementa() == null ? "" : p.ementa())
                .param("keywords", p.keywords()).param("apresentacao", p.dataApresentacao())
                .param("codSituacao", s == null ? null : s.codSituacao())
                .param("orgao", s == null ? null : s.idOrgaoCamara())
                .param("ultima", s == null ? null : s.dataHora())
                .param("url", p.urlInteiroTeor())
                .param("relator", s == null ? null : s.rapporteurChamberId())
                .param("regime", s == null ? null : s.regime())
                .param("despacho", s == null ? null : s.despacho())
                .param("principal", p.chamberMainId())
                .param("carga", cargaId)
                .update();
        int internal = jdbc.sql("SELECT id FROM core.proposicao WHERE id_camara = :id").param("id", p.idCamara())
                .query(Integer.class).single();

        jdbc.sql("DELETE FROM core.autoria WHERE proposicao_id = :p").param("p", internal).update();
        for (CompleteProposal.Author a : p.autores()) {
            if (a.codTipo() != null) {
                jdbc.sql("INSERT INTO core.tipo_autor (cod_camara, nome) VALUES (:cod, :nome) ON CONFLICT (cod_camara) DO NOTHING")
                        .param("cod", a.codTipo()).param("nome", a.tipo() == null ? "Tipo " + a.codTipo() : a.tipo())
                        .update();
            }
            jdbc.sql("""
                    INSERT INTO core.autoria (proposicao_id, ordem, deputado_id, orgao_id, nome, tipo_autor_id, proponente)
                    VALUES (:p, :ordem, (SELECT id FROM core.deputado WHERE id_camara = CAST(:dep AS integer)),
                            (SELECT id FROM core.orgao WHERE id_camara = CAST(:org AS integer)), :nome,
                            (SELECT id FROM core.tipo_autor WHERE cod_camara = CAST(:tipo AS integer)), :proponente)
                    ON CONFLICT (proposicao_id, ordem) DO NOTHING
                    """)
                    .param("p", internal).param("ordem", a.ordem()).param("dep", a.idDeputadoCamara())
                    .param("org", a.idOrgaoCamara()).param("nome", a.nome()).param("tipo", a.codTipo())
                    .param("proponente", a.proponente()).update();
        }

        jdbc.sql("DELETE FROM core.proposicao_tema WHERE proposicao_id = :p").param("p", internal).update();
        for (CompleteProposal.Topic t : p.temas()) {
            jdbc.sql("INSERT INTO core.tema (cod_camara, nome) VALUES (:cod, :nome) ON CONFLICT (cod_camara) DO NOTHING")
                    .param("cod", t.cod()).param("nome", t.nome()).update();
            jdbc.sql("""
                    INSERT INTO core.proposicao_tema (proposicao_id, tema_id, relevancia)
                    VALUES (:p, (SELECT id FROM core.tema WHERE cod_camara = :cod), :rel) ON CONFLICT DO NOTHING
                    """).param("p", internal).param("cod", t.cod()).param("rel", t.relevancia()).update();
        }

        for (CompleteProposal.ProcessingStep t : p.tramitacoes()) {
            if (t.descricaoTramitacao() != null) {
                jdbc.sql("INSERT INTO core.tipo_tramitacao (cod_camara, nome) VALUES (:cod, :nome) ON CONFLICT DO NOTHING")
                        .param("cod", t.codTipoTramitacao()).param("nome", t.descricaoTramitacao()).update();
            }
            if (t.codSituacao() != null) situacao(t.codSituacao(), t.descricaoSituacao());
            jdbc.sql("""
                    INSERT INTO core.tramitacao (proposicao_id, sequencia, data_hora, orgao_id, tipo_tramitacao_id,
                                                 situacao_id, regime, despacho)
                    VALUES (:p, :seq, :data, (SELECT id FROM core.orgao WHERE id_camara = CAST(:org AS integer)),
                            (SELECT id FROM core.tipo_tramitacao WHERE nome = :tipo),
                            (SELECT id FROM core.situacao_proposicao WHERE cod_camara = CAST(:sit AS integer)),
                            :regime, :despacho)
                    ON CONFLICT (proposicao_id, sequencia) DO UPDATE SET
                           data_hora = EXCLUDED.data_hora, orgao_id = EXCLUDED.orgao_id,
                           tipo_tramitacao_id = EXCLUDED.tipo_tramitacao_id, situacao_id = EXCLUDED.situacao_id,
                           regime = EXCLUDED.regime, despacho = EXCLUDED.despacho
                    """)
                    .param("p", internal).param("seq", t.sequencia()).param("data", t.dataHora())
                    .param("org", t.idOrgaoCamara()).param("tipo", t.descricaoTramitacao())
                    .param("sit", t.codSituacao()).param("regime", t.regime()).param("despacho", t.despacho())
                    .update();
        }
    }

    private void situacao(int cod, String nome) {
        jdbc.sql("""
                INSERT INTO core.situacao_proposicao (cod_camara, nome) VALUES (:cod, :nome)
                ON CONFLICT (cod_camara) DO UPDATE SET nome = EXCLUDED.nome
                 WHERE core.situacao_proposicao.nome LIKE 'Situação %' AND EXCLUDED.nome NOT LIKE 'Situação %'
                """).param("cod", cod).param("nome", nome == null ? "Situação " + cod : nome).update();
    }
}
