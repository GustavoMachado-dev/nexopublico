package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EnderecoIpTest {

    @Test
    void ipv4ContaPorEndereco() {
        assertThat(EnderecoIp.chave("203.0.113.7")).isEqualTo("203.0.113.7");
    }

    @Test
    void ipv6ContaPorPrefixo64() {
        String a = EnderecoIp.chave("2001:db8:1:2::1");
        assertThat(a).isEqualTo("20010db800010002::/64");
        assertThat(EnderecoIp.chave("2001:0db8:0001:0002:ffff:ffff:ffff:ffff")).isEqualTo(a);
        assertThat(EnderecoIp.chave("2001:db8:1:3::1")).isNotEqualTo(a);
    }

    @Test
    void ipv4MapeadoEmIpv6VoltaAoIpv4() {
        assertThat(EnderecoIp.chave("::ffff:203.0.113.7")).isEqualTo("203.0.113.7");
    }

    @Test
    void valorQueNaoEhIpVoltaComoVeio() {
        assertThat(EnderecoIp.chave("exemplo.com")).isEqualTo("exemplo.com");
        assertThat(EnderecoIp.chave("a:b:exemplo")).isEqualTo("a:b:exemplo");
        assertThat(EnderecoIp.chave(null)).isNull();
    }
}
