package br.dev.gfmachado.nexopublico.core.rule;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * Chave de um endereço IP para contagens por cliente (limite de requisições, visitas).
 *
 * IPv4: o próprio endereço. IPv6: o prefixo /64. Um provedor costuma entregar a cada cliente um /64 inteiro
 * (2^64 endereços); contar por endereço daria a quem tem um /64 uma cota nova a cada endereço. O custo é que
 * clientes distintos dentro do mesmo /64 contam como um só.
 *
 * Valores que não são um literal IP (por exemplo, um nome de máquina num cabeçalho) voltam como vieram: nunca
 * há consulta de DNS.
 */
public final class EnderecoIp {

    private static final Pattern LITERAL_IPV6 = Pattern.compile("[0-9A-Fa-f:.]+(%[0-9A-Za-z]+)?");

    private EnderecoIp() {}

    public static String chave(String ip) {
        if (ip == null || ip.indexOf(':') < 0 || !LITERAL_IPV6.matcher(ip).matches()) return ip;
        try {
            // Literal (só dígitos hexadecimais, ':' e '.'): getByName não consulta DNS.
            InetAddress endereco = InetAddress.getByName(ip);
            if (!(endereco instanceof Inet6Address)) return endereco.getHostAddress(); // ::ffff:a.b.c.d → IPv4
            byte[] bytes = endereco.getAddress();
            return HexFormat.of().formatHex(bytes, 0, 8) + "::/64";
        } catch (UnknownHostException e) {
            return ip;
        }
    }
}
