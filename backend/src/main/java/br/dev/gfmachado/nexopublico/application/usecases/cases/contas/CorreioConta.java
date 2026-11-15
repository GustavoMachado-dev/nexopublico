package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.cases.correio.Mensagem;
import br.dev.gfmachado.nexopublico.application.usecases.cases.correio.ModeloEmail;
import br.dev.gfmachado.nexopublico.core.exception.ServicoOcupadoException;
import br.dev.gfmachado.nexopublico.core.model.ParametrosConta;
import br.dev.gfmachado.nexopublico.core.port.conta.EnvioEmailPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.RegistroEmailPorta;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Envio dos e-mails das contas com teto diário (docs/spec-contas-ia-infra.md, 2.4). Códigos usam até o teto;
 * os demais e-mails (avisos), até o teto menos a reserva dos códigos. Um código que não cabe ou cujo envio falha
 * vira 503 para quem o pediu; um aviso que não cabe é descartado e registrado. Nada do conteúdo é gravado.
 */
@Component
public class CorreioConta {

    private static final Logger log = LoggerFactory.getLogger(CorreioConta.class);

    private final EnvioEmailPorta envio;
    private final RegistroEmailPorta registro;
    private final ParametrosConta parametros;

    public CorreioConta(EnvioEmailPorta envio, RegistroEmailPorta registro, ParametrosConta parametros) {
        this.envio = envio;
        this.registro = registro;
        this.parametros = parametros;
    }

    /** E-mail no modelo do site: texto simples e HTML com a identidade visual. */
    public EnvioEmailPorta.Email email(String para, Mensagem m, String descadastro) {
        return new EnvioEmailPorta.Email(para, m.assunto(), m.texto(), ModeloEmail.html(m, parametros.siteUrl()), descadastro);
    }

    /** E-mail com código: 503 se não couber no teto ou se o envio falhar. */
    public void codigo(String tipo, Long usuarioId, String para, Mensagem m) {
        if (enviadosHoje() >= parametros.emailTetoDiario()) {
            registro.registrar(usuarioId, tipo, RegistroEmailPorta.Situacao.RECUSADO_TETO);
            throw indisponivel();
        }
        try {
            envio.enviar(email(para, m, null));
            registro.registrar(usuarioId, tipo, RegistroEmailPorta.Situacao.ENVIADO);
        } catch (RuntimeException e) {
            log.error("Falha ao enviar e-mail {}: {}", tipo, e.toString());
            registro.registrar(usuarioId, tipo, RegistroEmailPorta.Situacao.FALHOU);
            throw indisponivel();
        }
    }

    /** E-mail de aviso (sem código): devolve false se não coube no teto ou falhou, sem interromper quem chamou. */
    public boolean aviso(String tipo, Long usuarioId, String para, Mensagem m) {
        return aviso(tipo, usuarioId, email(para, m, null));
    }

    /** Aviso com o e-mail completo (alertas, com o endereço de descadastro). */
    public boolean aviso(String tipo, Long usuarioId, EnvioEmailPorta.Email email) {
        if (enviadosHoje() >= parametros.emailTetoDiario() - parametros.emailReservaCodigos()) {
            registro.registrar(usuarioId, tipo, RegistroEmailPorta.Situacao.RECUSADO_TETO);
            return false;
        }
        try {
            envio.enviar(email);
            registro.registrar(usuarioId, tipo, RegistroEmailPorta.Situacao.ENVIADO);
            return true;
        } catch (RuntimeException e) {
            log.error("Falha ao enviar e-mail {}: {}", tipo, e.toString());
            registro.registrar(usuarioId, tipo, RegistroEmailPorta.Situacao.FALHOU);
            return false;
        }
    }

    /** Enviados desde a meia-noite UTC (o dia dos planos gratuitos dos serviços de e-mail). */
    private int enviadosHoje() {
        return registro.enviadosDesde(LocalDate.now(ZoneOffset.UTC).atStartOfDay().atOffset(ZoneOffset.UTC));
    }

    private static ServicoOcupadoException indisponivel() {
        return new ServicoOcupadoException("Serviço temporariamente indisponível. Tente novamente mais tarde.", 600);
    }
}
