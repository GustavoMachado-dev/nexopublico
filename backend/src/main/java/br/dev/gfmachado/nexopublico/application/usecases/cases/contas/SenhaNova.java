package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.core.exception.DadoInvalidoException;
import br.dev.gfmachado.nexopublico.core.port.conta.HashSenhaPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.SenhaVazadaPorta;
import br.dev.gfmachado.nexopublico.core.rule.PoliticaSenha;
import org.springframework.stereotype.Component;

/** Validação e hash de uma senha escolhida (cadastro, recuperação): política de tamanho e vazamentos conhecidos. */
@Component
public class SenhaNova {

    private final SenhaVazadaPorta vazadas;
    private final HashSenhaPorta hash;

    public SenhaNova(SenhaVazadaPorta vazadas, HashSenhaPorta hash) {
        this.vazadas = vazadas;
        this.hash = hash;
    }

    /** Hash da senha; 400 se não atende à política ou aparece em vazamentos. */
    String validarEGerarHash(String senha) {
        PoliticaSenha.problema(senha).ifPresent(p -> {
            throw new DadoInvalidoException("senha", p);
        });
        if (vazadas.vazada(senha)) {
            throw new DadoInvalidoException("senha",
                    "Esta senha aparece em vazamentos de dados conhecidos e pode ser adivinhada. Escolha outra.");
        }
        return hash.gerar(senha);
    }
}
