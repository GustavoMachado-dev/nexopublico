package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta;

import java.util.List;
import java.util.Optional;

/** Consultas de deputados. Ids de deputado são os da Câmara. */
public interface ConsultaDeputadosPorta {

    Pagina<DeputadosConsulta.Listagem> listar(DeputadosConsulta.Filtro filtro);

    /** Perfil com as métricas na legislatura informada (ou na última do deputado, se null). */
    Optional<DeputadosConsulta.Perfil> perfil(int id, Integer legislatura);

    /** Medianas da Câmara (partido null) ou de um partido (sigla atual) na legislatura. */
    DeputadosConsulta.Medianas medianas(int legislatura, String partido);

    /** Valores de cada métrica entre os deputados da legislatura (a base das medianas da Câmara). */
    DeputadosConsulta.Distribuicao distribuicao(int legislatura);

    Pagina<DeputadosConsulta.Voto> votos(DeputadosConsulta.FiltroVotos filtro);

    Pagina<DeputadosConsulta.Autoria> autorias(DeputadosConsulta.FiltroAutorias filtro);

    DeputadosConsulta.Atuacao atuacao(int id, int legislatura);

    List<DeputadosConsulta.Mandato> trajetoria(int id);

    boolean existe(int id);
}
