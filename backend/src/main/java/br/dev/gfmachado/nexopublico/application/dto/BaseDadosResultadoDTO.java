package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.model.ConjuntoExportacao;
import br.dev.gfmachado.nexopublico.core.model.Exportacao;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenciasConsulta;
import br.dev.gfmachado.nexopublico.core.port.ExportacaoPorta;

import java.util.List;

/**
 * Um conjunto da base para download.
 *
 * @param arquivos Arquivos atuais, um por ano.
 * @param origens  Cargas de origem desses arquivos (arquivo da Câmara, data, SHA-256).
 */
public record BaseDadosResultadoDTO(ConjuntoExportacao conjunto, ExportacaoPorta.Dicionario dicionario,
                                    List<Exportacao> arquivos, List<ReferenciasConsulta.UltimaCarga> origens) {}
