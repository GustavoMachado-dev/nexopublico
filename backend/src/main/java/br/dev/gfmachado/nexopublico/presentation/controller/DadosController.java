package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.ExportacaoService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao.AbrirExportacaoUsecase;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.ConjuntoExportacao;
import br.dev.gfmachado.nexopublico.presentation.api.DadosApi;
import br.dev.gfmachado.nexopublico.presentation.mapping.DadosMapper;
import br.dev.gfmachado.nexopublico.presentation.mapping.Datas;
import br.dev.gfmachado.nexopublico.presentation.response.DadosResponse;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
public class DadosController implements DadosApi {

    private static final Pattern ARQUIVO = Pattern.compile("(\\d{4})\\.csv\\.gz");

    private final ExportacaoService service;

    public DadosController(ExportacaoService service) {
        this.service = service;
    }

    @Override
    public DadosResponse.Catalogo catalogo() {
        return DadosMapper.catalogo(service.catalogo());
    }

    @Override
    public Map<String, Object> pacote(String conjunto) {
        ConjuntoExportacao c = conjunto(conjunto);
        return service.catalogo().stream().filter(x -> x.conjunto() == c).findFirst()
                .map(DadosMapper::pacote).orElseThrow();
    }

    /**
     * O corpo vai direto do disco (Resource): o Spring responde 206 a Range e 304 a If-None-Match igual ao ETag.
     * Fica fora de CacheHttpFilter, que guardaria o arquivo inteiro em memória para calcular um ETag.
     */
    @Override
    public ResponseEntity<Resource> arquivo(String conjunto, String arquivo, String range, String seNaoCorresponder,
                                            String cliente) {
        ConjuntoExportacao c = conjunto(conjunto);
        Matcher m = ARQUIVO.matcher(arquivo);
        if (!m.matches()) throw new RecursoNaoEncontradoException("arquivo da base", conjunto + "/" + arquivo);
        int ano = Integer.parseInt(m.group(1));
        boolean novo = seNaoCorresponder == null && (range == null || range.strip().startsWith("bytes=0-"));
        AbrirExportacaoUsecase.Arquivo a = service.abrir(new AbrirExportacaoUsecase.Pedido(c, ano, cliente, novo, Datas.hoje()));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/gzip"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("nexopublico-" + c.codigo() + "-" + ano + ".csv.gz").build().toString())
                .eTag(a.exportacao().sha256())
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                .body(new FileSystemResource(a.caminho()));
    }

    private static ConjuntoExportacao conjunto(String codigo) {
        return ConjuntoExportacao.doCodigo(codigo).orElseThrow(() -> new RecursoNaoEncontradoException("conjunto da base", codigo));
    }
}
