package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IpAddressTest {

    @Test
    void ipv4CountsByAddress() {
        assertThat(IpAddress.key("203.0.113.7")).isEqualTo("203.0.113.7");
    }

    @Test
    void ipv6CountsByPrefix64() {
        String a = IpAddress.key("2001:db8:1:2::1");
        assertThat(a).isEqualTo("20010db800010002::/64");
        assertThat(IpAddress.key("2001:0db8:0001:0002:ffff:ffff:ffff:ffff")).isEqualTo(a);
        assertThat(IpAddress.key("2001:db8:1:3::1")).isNotEqualTo(a);
    }

    @Test
    void ipv6PrefixKeyGroupsByNetwork48() {
        assertThat(IpAddress.networkKey(IpAddress.key("2001:db8:1:2::1"))).isEqualTo("20010db80001::/48");
        assertThat(IpAddress.networkKey(IpAddress.key("2001:db8:1:ff::1"))).isEqualTo("20010db80001::/48");
        assertThat(IpAddress.networkKey(IpAddress.key("2001:db8:2:2::1"))).isEqualTo("20010db80002::/48");
    }

    @Test
    void networkKeyIsNullForIpv4AndOtherValues() {
        assertThat(IpAddress.networkKey("203.0.113.7")).isNull();
        assertThat(IpAddress.networkKey("a:b:exemplo")).isNull();
        assertThat(IpAddress.networkKey(null)).isNull();
    }

    @Test
    void ipv4MappedInIpv6ReturnsToIpv4() {
        assertThat(IpAddress.key("::ffff:203.0.113.7")).isEqualTo("203.0.113.7");
    }

    @Test
    void nonIpValueReturnsUnchanged() {
        assertThat(IpAddress.key("exemplo.com")).isEqualTo("exemplo.com");
        assertThat(IpAddress.key("a:b:exemplo")).isEqualTo("a:b:exemplo");
        assertThat(IpAddress.key(null)).isNull();
    }
}
