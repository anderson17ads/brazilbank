package br.com.anderson17ads.brazilbank.adapters.inbound.ratelimit;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.Arrays;

/**
 * Who is counted by the limit: the IPv4 address, or the IPv6 network (/64). Anyone with IPv6 usually gets a whole
 * /64, billions of addresses: counted one by one, each request could come from a new address.
 */
final class ClientAddress {
    private static final int IPV6_NETWORK_BYTES = 8;

    private ClientAddress() {
    }

    /**
     * @param remoteAddress the address that connected (the servlet's remote address), never a header the client
     *                      writes, such as X-Forwarded-For
     */
    static String of(String remoteAddress) {
        // ofLiteral only parses: it never asks DNS
        InetAddress address = InetAddress.ofLiteral(remoteAddress);
        if (address instanceof Inet6Address) {
            byte[] network = Arrays.copyOf(address.getAddress(), address.getAddress().length);
            Arrays.fill(network, IPV6_NETWORK_BYTES, network.length, (byte) 0);
            return InetAddress.ofLiteral(toLiteral(network)).getHostAddress() + "/64";
        }
        return address.getHostAddress();
    }

    private static String toLiteral(byte[] ipv6) {
        StringBuilder literal = new StringBuilder();
        for (int i = 0; i < ipv6.length; i += 2) {
            if (i > 0) {
                literal.append(':');
            }
            literal.append(Integer.toHexString(((ipv6[i] & 0xff) << 8) | (ipv6[i + 1] & 0xff)));
        }
        return literal.toString();
    }
}
