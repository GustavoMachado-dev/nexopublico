package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.Message;
import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.Message.Button;
import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.Message.Code;
import br.dev.gfmachado.nexopublico.application.usecases.cases.mail.Message.Paragraph;

import java.util.List;

/**
 * Texts of the account emails, in blocks rendered as plain text and HTML by EmailTemplate.
 * They carry no tracking, state why the email was sent and what to do if the person did not
 * ask for anything. A code goes in the subject and in the body, so it shows up in the phone
 * notification.
 */
final class AccountMessages {

    /** Footer of every account email: the site and why this address received the email. */
    private static final List<Message.ParliamentaryBloc> FOOTER = List.of(
        new Paragraph("NexoPúblico: dados abertos da Câmara dos Deputados."),
        new Paragraph("Este e-mail foi enviado porque alguém usou este endereço no site. Se não foi você, ignore-o: nada muda na sua conta sem o código.")
    );

    /** Static helpers only; the class is not instantiated. */
    private AccountMessages() {}

    /** Builds a message with the subject and the blocks, in order, followed by the common footer. */
    private static Message message(String subject, Message.ParliamentaryBloc... blocks) {
        return new Message(
            subject,
            List.of(blocks),
            FOOTER
        );
    }

    /** Registration code, valid for 10 minutes and for a single use. */
    static Message registrationCode(String code) {
        return message(
            "Seu código do NexoPúblico: " + code,
            new Paragraph("Use este código para confirmar o cadastro no NexoPúblico:"),
            new Code(code),
            new Paragraph("Ele vale por 10 minutos e pode ser usado uma vez.")
        );
    }

    /**
     * Notice sent in place of the registration code when the address already has an account,
     * with links to sign in and to recover the password.
     */
    static Message registrationAlreadyExists(String siteUrl) {
        return message(
            "Tentativa de cadastro com seu e-mail",
            new Paragraph("Alguém tentou criar uma conta no NexoPúblico com este e-mail, que já tem uma conta."),
            new Paragraph("Se foi você, entre na conta ou crie uma senha nova."),
            new Button("Entrar", siteUrl + "/entrar"),
            new Message.Link("Recuperar a senha", siteUrl + "/recuperar-senha")
        );
    }

    /** Password recovery code, valid for 10 minutes; the change ends every open session. */
    static Message recoveryCode(String code) {
        return message(
            "Código para trocar sua senha: " + code,
            new Paragraph("Use este código para criar uma senha nova no NexoPúblico:"),
            new Code(code),
            new Paragraph("Ele vale por 10 minutos. Depois da troca, todas as sessões abertas são encerradas.")
        );
    }

    /** Code sent to the new address of an email change, valid for 10 minutes. */
    static Message emailChangeCode(String code) {
        return message(
            "Código para confirmar seu novo e-mail: " + code,
            new Paragraph("Use este código para passar a usar este endereço na sua conta do NexoPúblico:"),
            new Code(code),
            new Paragraph("Ele vale por 10 minutos.")
        );
    }

    /**
     * Notice sent to the previous address after an email change.
     *
     * @param newValue the account's new email address
     * @param contact address to write to when the person does not recognize the change
     */
    static Message changedEmail(String newValue, String contact) {
        return message(
            "O e-mail da sua conta foi trocado",
            new Paragraph("O e-mail da sua conta no NexoPúblico passou a ser " + newValue + ". Este endereço deixou de receber os e-mails da conta."),
            new Paragraph("Caso não reconheça esta alteração, escreva para " + contact + ".")
        );
    }

    /** Notice sent to an address that already has an account when another account tries to switch to it. */
    static Message emailInUse() {
        return message(
            "Tentativa de usar seu e-mail em outra conta",
            new Paragraph("Alguém tentou trocar o e-mail de outra conta do NexoPúblico para este endereço, que já tem uma conta. Nada foi alterado.")
        );
    }

    /** Account deletion code, valid for 10 minutes; the deletion is immediate and cannot be undone. */
    static Message deletionCode(String code) {
        return message(
            "Código para excluir sua conta: " + code,
            new Paragraph("Use este código para excluir sua conta do NexoPúblico:"),
            new Code(code),
            new Paragraph("Ele vale por 10 minutos. A exclusão apaga o e-mail, o perfil, a senha e as sessões na hora e não pode ser desfeita.")
        );
    }

    /** Notice sent after 12 months without use: the account is deleted in 30 days unless the person signs in. */
    static Message inactivityNotice(String siteUrl) {
        return message(
            "Sua conta do NexoPúblico será excluída em 30 dias",
            new Paragraph("Sua conta no NexoPúblico não é usada há 12 meses. Para guardar o mínimo de dados pessoais, contas sem uso são excluídas: esta será apagada em 30 dias."),
            new Paragraph("Para manter a conta, basta entrar até lá."),
            new Button("Entrar na conta", siteUrl + "/entrar")
        );
    }
}
