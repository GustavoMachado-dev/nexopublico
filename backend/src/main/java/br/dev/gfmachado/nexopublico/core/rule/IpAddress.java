package br.dev.gfmachado.nexopublico.core.rule;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * Key of an IP address for per-client counts (rate limiting, visits).
 *
 * IPv4: the address itself. IPv6: the /64 prefix. A provider usually gives each customer a whole /64
 * (2^64 addresses); counting per address would give whoever holds a /64 a fresh quota for each address. The cost
 * is that distinct clients within the same /64 count as one.
 *
 * Values that are not an IP literal (for example, a host name in a header) are returned as they came: there is
 * never a DNS lookup.
 */
public final class IpAddress {

    private static final Pattern IPV6_LITERAL = Pattern.compile("[0-9A-Fa-f:.]+(%[0-9A-Za-z]+)?");
    private static final Pattern PREFIX_64_KEY = Pattern.compile("[0-9a-f]{16}::/64");

    private IpAddress() {}

    /** Count key of the address: IPv4 as it is, IPv6 as its /64 prefix, anything else unchanged. */
    public static String key(String ip) {
        /** IPv4 or not an IPv6 literal: returned as it came. */
        if (ip == null || ip.indexOf(':') < 0 || !IPV6_LITERAL.matcher(ip).matches()) return ip;

        try {
            /** Literal (only hex digits, ':' and '.'): getByName does not query DNS. */
            InetAddress address = InetAddress.getByName(ip);

            /** ::ffff:a.b.c.d → IPv4. */
            if (!(address instanceof Inet6Address)) return address.getHostAddress();

            /** The first 8 bytes: the /64 prefix. */
            byte[] bytes = address.getAddress();
            return HexFormat.of().formatHex(bytes, 0, 8) + "::/64";
        } catch (UnknownHostException e) {
            return ip;
        }
    }

    /**
     * Key of the /48 network of an IPv6 /64 key, for limits that must also hold across the /64 prefixes of one
     * network (the account e-mail limits): whoever holds a /48 has 65,536 of them. Null for IPv4 and any other value.
     */
    public static String networkKey(String key) {
        /** Only the keys made by key(): the 16 hex digits of the /64 prefix. */
        if (key == null || !PREFIX_64_KEY.matcher(key).matches()) return null;

        /** The first 6 bytes (12 hex digits): the /48 prefix. */
        return key.substring(0, 12) + "::/48";
    }
}
