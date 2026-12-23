package io.github.khushkelowna.library.release;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OptionsTest {
  private static Options parse(String... args) {
    return Options.parse(args);
  }

  @Test
  @DisplayName("REQ-CLI-001: reads a command, values and switches")
  void parses() {
    Options options = parse("experiment", "--check", "--jobs", "4");

    assertThat(options.command()).isEqualTo("experiment");
    assertThat(options.has("check")).isTrue();
    assertThat(options.number("jobs", 2)).isEqualTo(4);
    assertThat(parse("experiment").number("jobs", 2)).isEqualTo(2);
  }

  @Test
  @DisplayName("REQ-CLI-001: refuses what it does not understand")
  void refuses() {
    assertThatThrownBy(() -> parse()).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> parse("check", "extra")).hasMessageContaining("extra");
    assertThatThrownBy(() -> parse("check", "--nope").allow("check")).hasMessageContaining("nope");
    assertThatThrownBy(() -> parse("check", "--released").require("released"))
        .hasMessageContaining("--released");
    assertThatThrownBy(() -> parse("x", "--jobs", "0").number("jobs", 2))
        .hasMessageContaining("at least 1");
    assertThatThrownBy(() -> parse("x", "--jobs", "two").number("jobs", 2))
        .hasMessageContaining("a number");
  }
}
