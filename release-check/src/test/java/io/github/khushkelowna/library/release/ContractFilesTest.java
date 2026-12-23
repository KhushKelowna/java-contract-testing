package io.github.khushkelowna.library.release;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ContractFilesTest {
  @Test
  @DisplayName("REQ-CON-002: the same needs always give the same file")
  void normalises() throws IOException {
    String one =
        """
        {"interactions": [
          {"description": "b", "key": "1", "comments": {"testname": "x"}},
          {"description": "a", "key": "2"}],
         "metadata": {"pact-jvm": {"version": "1"}, "pactSpecification": {"version": "4.0"}}}
        """;
    String other =
        """
        {"interactions": [{"description": "a"}, {"description": "b"}],
         "metadata": {"pact-jvm": {"version": "2"}, "pactSpecification": {"version": "4.0"}}}
        """;

    assertThat(ContractFiles.normalise(one))
        .isEqualTo(ContractFiles.normalise(other))
        .doesNotContain("testname", "pact-jvm");
  }
}
