package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

/**
 * Textos dos e-mails das contas: texto simples, sem rastreamento, com o motivo do envio e o que fazer se a pessoa
 * não pediu nada. O código vai no assunto e no corpo, para aparecer na notificação do celular.
 */
final class MensagensConta {

    record Mensagem(String assunto, String texto) {}

    private static final String RODAPE = """

            —
            NexoPúblico: dados abertos da Câmara dos Deputados.
            Este e-mail foi enviado porque alguém usou este endereço no site. Se não foi você, ignore-o: nada muda na
            sua conta sem o código.""";

    private MensagensConta() {}

    static Mensagem codigoCadastro(String codigo) {
        return new Mensagem("Seu código do NexoPúblico: " + codigo, """
                Use este código para confirmar o cadastro no NexoPúblico:

                    %s

                Ele vale por 10 minutos e pode ser usado uma vez.""".formatted(codigo) + RODAPE);
    }

    static Mensagem cadastroJaExiste(String siteUrl) {
        return new Mensagem("Tentativa de cadastro com seu e-mail", """
                Alguém tentou criar uma conta no NexoPúblico com este e-mail, que já tem uma conta.

                Se foi você, entre em %s/entrar ou recupere a senha em %s/recuperar-senha.""".formatted(siteUrl, siteUrl) + RODAPE);
    }

    static Mensagem codigoRecuperacao(String codigo) {
        return new Mensagem("Código para trocar sua senha: " + codigo, """
                Use este código para criar uma senha nova no NexoPúblico:

                    %s

                Ele vale por 10 minutos. Depois da troca, todas as sessões abertas são encerradas.""".formatted(codigo) + RODAPE);
    }

    static Mensagem codigoTrocaEmail(String codigo) {
        return new Mensagem("Código para confirmar seu novo e-mail: " + codigo, """
                Use este código para passar a usar este endereço na sua conta do NexoPúblico:

                    %s

                Ele vale por 10 minutos.""".formatted(codigo) + RODAPE);
    }

    static Mensagem emailTrocado(String novo) {
        return new Mensagem("O e-mail da sua conta foi trocado", """
                O e-mail da sua conta no NexoPúblico passou a ser %s. Este endereço deixou de receber os e-mails da conta.

                Se não foi você, escreva para privacidade@ (no domínio do site) informando o ocorrido.""".formatted(novo) + RODAPE);
    }

    static Mensagem emailEmUso() {
        return new Mensagem("Tentativa de usar seu e-mail em outra conta", """
                Alguém tentou trocar o e-mail de outra conta do NexoPúblico para este endereço, que já tem uma conta.
                Nada foi alterado.""" + RODAPE);
    }

    static Mensagem codigoExclusao(String codigo) {
        return new Mensagem("Código para excluir sua conta: " + codigo, """
                Use este código para excluir sua conta do NexoPúblico:

                    %s

                Ele vale por 10 minutos. A exclusão apaga o e-mail, o perfil, a senha e as sessões na hora e não pode ser desfeita.""".formatted(codigo) + RODAPE);
    }

    static Mensagem avisoInatividade(String siteUrl) {
        return new Mensagem("Sua conta do NexoPúblico será excluída em 30 dias", """
                Sua conta no NexoPúblico não é usada há 12 meses. Para guardar o mínimo de dados pessoais, contas sem uso
                são excluídas: esta será apagada em 30 dias.

                Para manter a conta, basta entrar em %s/entrar até lá.""".formatted(siteUrl) + RODAPE);
    }
}
