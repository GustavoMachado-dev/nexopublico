package br.dev.gfmachado.nexopublico.application.usecases.cases.visits;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class DailySaltTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 10, 17);
    private static final String UA = "Mozilla/5.0 Firefox/140.0";

    @Test
    void sameBrowserOnSameDayHasSameHash() {
        DailySalt salt = new DailySalt();
        DailySalt.Result first = salt.identify(TODAY, "200.1.2.3", UA);
        DailySalt.Result second = salt.identify(TODAY, "200.1.2.3", UA);

        assertThat(first.newSalt()).isTrue();
        assertThat(second.newSalt()).isFalse();
        assertThat(second.hash()).isEqualTo(first.hash()).hasSize(32);
        assertThat(salt.identify(TODAY, "200.1.2.4", UA).hash()).isNotEqualTo(first.hash());
        assertThat(salt.identify(TODAY, "200.1.2.3", UA + " ").hash()).isNotEqualTo(first.hash());
    }

    @Test
    void nextDaySaltChangesAndVisitsCannotBeLinked() {
        DailySalt salt = new DailySalt();
        byte[] today = salt.identify(TODAY, "200.1.2.3", UA).hash();
        DailySalt.Result tomorrow = salt.identify(TODAY.plusDays(1), "200.1.2.3", UA);

        assertThat(tomorrow.newSalt()).isTrue();
        assertThat(tomorrow.hash()).isNotEqualTo(today);
    }

    @Test
    void ipKeyGroupsIpv6By64AndChangesDaily() {
        DailySalt salt = new DailySalt();
        String a = salt.identify(TODAY, "2001:db8:1:2::1", UA).ipKey();
        assertThat(salt.identify(TODAY, "2001:db8:1:2::ff", "outro").ipKey()).isEqualTo(a);
        assertThat(salt.identify(TODAY, "2001:db8:1:3::1", UA).ipKey()).isNotEqualTo(a);
        assertThat(salt.identify(TODAY.plusDays(1), "2001:db8:1:2::1", UA).ipKey()).isNotEqualTo(a);
    }

    @Test
    void browsersPerIpCapResetsOnSaltChange() {
        DailySalt salt = new DailySalt();
        String ip = salt.identify(TODAY, "200.1.2.3", UA).ipKey();
        for (int i = 0; i < DailySalt.MAX_BROWSERS_PER_IP; i++) salt.countBrowser(ip);
        assertThat(salt.belowCap(ip)).isFalse();

        String tomorrow = salt.identify(TODAY.plusDays(1), "200.1.2.3", UA).ipKey();
        assertThat(salt.belowCap(tomorrow)).isTrue();
    }
}
