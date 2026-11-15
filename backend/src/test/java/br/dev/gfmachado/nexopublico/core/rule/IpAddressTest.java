package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IpAddressTest {

    @Test
    void ipv4ContaPorEndereco() {
        assertThat(IpAddress.chave("203.0.113.7")).isEqualTo("203.0.113.7");
    }

    @Test
    void ipv6ContaPorPrefixo64() {
        String a = IpAddress.chave("2001:db8:1:2::1");
        assertThat(a).isEqualTo("20010db800010002::/64");
        assertThat(IpAddress.chave("2001:0db8:0001:0002:ffff:ffff:ffff:ffff")).isEqualTo(a);
        assertThat(IpAddress.chave("2001:db8:1:3::1")).isNotEqualTo(a);
    }

    @Test
    void ipv4MapeadoEmIpv6VoltaAoIpv4() {
        assertThat(IpAddress.chave("::ffff:203.0.113.7")).isEqualTo("203.0.113.7");
    }

    @Test
    void valorQueNaoEhIpVoltaComoVeio() {
        assertThat(IpAddress.chave("exemplo.com")).isEqualTo("exemplo.com");
        assertThat(IpAddress.chave("a:b:exemplo")).isEqualTo("a:b:exemplo");
        assertThat(IpAddress.chave(null)).isNull();
    }
}
