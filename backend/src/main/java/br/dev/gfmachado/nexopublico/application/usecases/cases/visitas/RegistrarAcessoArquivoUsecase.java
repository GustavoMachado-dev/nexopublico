package br.dev.gfmachado.nexopublico.application.usecases.cases.visitas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.AcessoArquivoPorta;
import br.dev.gfmachado.nexopublico.core.rule.AcessoArquivo;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Conta uma requisição de arquivo informada pelo servidor do site (imagem de prévia, sitemap, feed). Tipo ou
 * detalhe fora dos conjuntos aceitos (ver AcessoArquivo) é ignorado.
 *
 * @return true se contou.
 */
@Component
public class RegistrarAcessoArquivoUsecase implements Usecase<RegistrarAcessoArquivoUsecase.Pedido, Boolean> {

    /** @param userAgent Usado só para deduzir a plataforma; não é gravado. */
    public record Pedido(LocalDate dia, String tipo, String detalhe, String userAgent) {}

    private final AcessoArquivoPorta acessos;

    public RegistrarAcessoArquivoUsecase(AcessoArquivoPorta acessos) {
        this.acessos = acessos;
    }

    @Override
    public Boolean executar(Pedido pedido) {
        if (!AcessoArquivo.TIPOS_DO_SITE.contains(pedido.tipo())) return false;
        return AcessoArquivo.detalhe(pedido.tipo(), pedido.detalhe(), pedido.userAgent())
                .map(detalhe -> {
                    acessos.registrar(pedido.dia(), pedido.tipo(), detalhe);
                    return true;
                })
                .orElse(false);
    }
}
