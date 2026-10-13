package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.consulta.AnalisesConsulta;

import java.util.List;

/** Dados brutos para as análises numéricas feitas em memória no core. */
public interface ConsultaAnalisesPorta {

    /** Votos Sim/Não nas votações nominais do Plenário da legislatura. */
    List<AnalisesConsulta.VotoBinario> votosPlenario(int legislatura);

    /** Partido e UF mais recentes de cada deputado da legislatura (id da Câmara). */
    List<AnalisesConsulta.DeputadoInfo> deputados(int legislatura);

    /** Membros (ids de deputado) de cada frente da legislatura. */
    List<AnalisesConsulta.MembrosFrente> membrosFrentes(int legislatura);

    /** Tempo de passagem por órgão nas tramitações do ano; tipos = siglas (ex.: PL) ou vazio para todos. */
    List<AnalisesConsulta.Gargalo> gargalos(int ano, List<String> tipos, int minimoPassagens);
}
