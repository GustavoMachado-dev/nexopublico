package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.ReferenciasService;
import br.dev.gfmachado.nexopublico.application.service.VisitasService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visitas.RegistrarAcessoArquivoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visitas.RegistrarVisitaUsecase;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.TipoIndice;
import br.dev.gfmachado.nexopublico.presentation.api.InternoApi;
import br.dev.gfmachado.nexopublico.presentation.mapping.Datas;
import br.dev.gfmachado.nexopublico.presentation.mapping.IndiceMapper;
import br.dev.gfmachado.nexopublico.presentation.response.IndiceResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InternoController implements InternoApi {

    private final VisitasService visitas;
    private final ReferenciasService referencias;

    public InternoController(VisitasService visitas, ReferenciasService referencias) {
        this.visitas = visitas;
        this.referencias = referencias;
    }

    @Override
    public ResponseEntity<Void> registrarVisita(Visita visita) {
        visitas.registrar(new RegistrarVisitaUsecase.Pedido(Datas.hoje(), visita.ip(), visita.userAgent(), visita.referer(),
                visita.tipo()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> registrarAcesso(Acesso acesso) {
        visitas.registrarAcesso(new RegistrarAcessoArquivoUsecase.Pedido(Datas.hoje(), acesso.tipo(), acesso.detalhe(),
                acesso.userAgent()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public IndiceResponse.Resumo indice() {
        return IndiceMapper.resumo(referencias.indice());
    }

    @Override
    public IndiceResponse.Pagina indice(String tipo, int pagina) {
        TipoIndice t = TipoIndice.doCaminho(tipo).orElseThrow(() -> new RecursoNaoEncontradoException("tipo do índice", tipo));
        return IndiceMapper.pagina(t, pagina, referencias.indice(t, pagina));
    }
}
