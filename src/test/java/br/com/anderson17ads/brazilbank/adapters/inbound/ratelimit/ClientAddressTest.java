package br.com.anderson17ads.brazilbank.adapters.inbound.ratelimit;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClientAddressTest {

    @Test
    void shouldCountEachIpv4AddressAlone() {
        assertThat(ClientAddress.of("203.0.113.7")).isEqualTo("203.0.113.7");
        assertThat(ClientAddress.of("203.0.113.8")).isNotEqualTo(ClientAddress.of("203.0.113.7"));
    }

    @Test
    void shouldCountTheAddressesOfAnIpv6NetworkTogetherWhenTheyShareTheFirst64Bits() {
        // when
        String first = ClientAddress.of("2001:db8:1:2:aaaa:bbbb:cccc:dddd");
        String sameNetwork = ClientAddress.of("2001:db8:1:2::1");
        String otherNetwork = ClientAddress.of("2001:db8:1:3::1");

        // then
        assertThat(first).isEqualTo(sameNetwork).isEqualTo("2001:db8:1:2:0:0:0:0/64");
        assertThat(otherNetwork).isNotEqualTo(first);
    }

    @Test
    void shouldNeverAskDnsForANameInPlaceOfAnAddress() {
        assertThatThrownBy(() -> ClientAddress.of("example.com")).isInstanceOf(IllegalArgumentException.class);
    }
}
