package vn.radartygia.dataimport.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class CellValuesTest {

    @Test
    void acceptsVietnameseAndPlainNumberFormats() {
        assertThat(CellValues.decimal("2,15", 4)).isEqualByComparingTo("2.15");
        assertThat(CellValues.decimal("1.234,5", 2)).isEqualByComparingTo("1234.5");
        assertThat(CellValues.decimal("1,234.5", 2)).isEqualByComparingTo("1234.5");
        assertThat(CellValues.decimal("25755", 6)).isEqualByComparingTo("25755");
        assertThat(CellValues.decimal(" 1024500.0 ", 2).toPlainString()).isEqualTo("1024500.00");
        assertThat(CellValues.decimal("1.5", 2)).isEqualByComparingTo("1.5");
        assertThat(CellValues.decimal("5.000.000", 2)).isEqualByComparingTo("5000000");
        assertThat(CellValues.decimal("5,000,000", 2)).isEqualByComparingTo("5000000");
    }

    @Test
    void rejectsGarbageAndExtraPrecisionInsteadOfRounding() {
        assertThatThrownBy(() -> CellValues.decimal("abc", 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CellValues.decimal("1,2,3", 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CellValues.decimal("1e5", 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CellValues.decimal("1.234", 2)).hasMessageContaining("tối đa 2");
        assertThatThrownBy(() -> CellValues.positive("0", 2)).hasMessageContaining("lớn hơn 0");
        assertThatThrownBy(() -> CellValues.integer("2.5", 1, 10)).hasMessageContaining("số nguyên");
        assertThatThrownBy(() -> CellValues.integer("400", 1, 365)).hasMessageContaining("từ 1 đến 365");
    }

    @Test
    void parsesDatesInSupportedFormats() {
        assertThat(CellValues.date("2026-11-19")).isEqualTo(LocalDate.of(2026, 11, 19));
        assertThat(CellValues.date("19/11/2026")).isEqualTo(LocalDate.of(2026, 11, 19));
        assertThat(CellValues.date("5/1/2027")).isEqualTo(LocalDate.of(2027, 1, 5));
        assertThat(CellValues.date("46345")).isEqualTo(LocalDate.of(2026, 11, 19)); // Excel serial
        assertThatThrownBy(() -> CellValues.date("31/02/2026")).hasMessageContaining("không tồn tại");
        assertThatThrownBy(() -> CellValues.date("2026/11/19")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void parsesBooleansAndCurrencies() {
        assertThat(CellValues.bool("Có")).isTrue();
        assertThat(CellValues.bool("khong")).isFalse();
        assertThat(CellValues.bool("")).isFalse();
        assertThatThrownBy(() -> CellValues.bool("maybe")).isInstanceOf(IllegalArgumentException.class);
        assertThat(CellValues.currency("usd", false)).isEqualTo("USD");
        assertThatThrownBy(() -> CellValues.currency("VND", false)).hasMessageContaining("khác VND");
        assertThatThrownBy(() -> CellValues.currency("XYZ1", true)).isInstanceOf(IllegalArgumentException.class);
    }
}
